# Lần 1 (30/11/2026): giao diện, mô tả chức năng, PIN, lưu thông tin lên thẻ

> Soạn 02/12/2026. Mọi kết quả APDU trong file đã **chạy thật trên thẻ giả lập** hôm nay ([kich-ban/lan1-jcide.apdu](kich-ban/lan1-jcide.apdu), 38/38). **Đã chạy trên JCIDE 7.3.0.0 ngày 02/12 tối**: build 0 lỗi 0 cảnh báo, kịch bản 38/38 trên thẻ ảo, 13 bước demo trên phần mềm `pcsc` ([kiem-tra-02-12.md mục 6](kiem-tra-02-12.md#6-nhật-ký-chạy-trên-jcide), video [lan1.mp4](video/lan1.mp4)). Cài đặt từng bước: [cai-dat-cau-hinh.md](cai-dat-cau-hinh.md).
> Số dòng mã trỏ vào [StudentCard.java](../code/applet/src/sinhvien/StudentCard.java) bản hiện tại (861 dòng).

## 1. Yêu cầu và cô sẽ nhìn vào đâu

| Yêu cầu nguyên văn | Cô muốn thấy | Nhóm đưa ra bằng | Tài liệu nguồn |
|---|---|---|---|
| Lên được giao diện cho phần mềm trên máy tính | Phần mềm mở được, có màn hình cho từng chức năng, không phải chỉ Debug Shell | Phần mềm Swing + FlatLaf chạy thật, nối thẻ ảo JCIDE | [th8 mục 3](../th/th8-ket-noi-phan-mem-csdl.md#3-các-màn-hình), [ảnh](../images/giao-dien/) |
| Lên được ý tưởng chung cho bài toán, mô tả rõ ràng, chi tiết các chức năng | Nhóm hiểu bài toán thật, chức năng cụ thể, có ranh giới | 5 vấn đề, 4 tác nhân, 11 chức năng F1–F11 kèm mốc, thông tin lưu trên thẻ, ngoài phạm vi | [01-de-tai.md](../01-de-tai.md) |
| Tạo mã PIN, thay đổi, kiểm tra mã PIN, có cơ chế giới hạn số lần nhập sai | Nhập sai thấy "còn x lần", sai đủ lần thì khóa, đổi PIN được | Demo trên phần mềm + Nhật ký APDU (`63 C2`, `63 C1`, `69 83`) | mục 7.3–7.6 |
| Triển khai lưu thông tin lên thẻ | Ghi thông tin xuống thẻ, rút thẻ, đọc lại vẫn đúng | Phát hành thẻ ghi INFO + CONTACT; Thông tin thẻ đọc lại; sửa quê quán | mục 7.7 |

Tiêu chí điểm liên quan trực tiếp: **Khởi tạo thẻ (0,5)**, **Thay đổi mã PIN, mã hóa mã PIN (0,5)**, **Thay đổi thông tin cá nhân (0,5)**, **Giao diện đẹp (0,5)**.

## 2. Đã có gì, chưa có gì

### 2.1 Đối chiếu chi tiết

| Ý | Trên thẻ (lệnh, dòng mã) | Trên phần mềm | Đã kiểm | Còn thiếu |
|---|---|---|---|---|
| Tạo PIN | `INIT_CARD 30`, PIN ban đầu + PUK nằm trong lệnh, lưu dạng băm ([447–493](../code/applet/src/sinhvien/StudentCard.java#L447)) | Màn **Phát hành thẻ**: nhập PIN 6 số, sinh PUK 8 số | SimTest, kịch bản Lần 1 dòng 7 | JCIDE |
| Kiểm PIN | `VERIFY_PIN 21` ([371–381](../code/applet/src/sinhvien/StudentCard.java#L371)) | Hộp thoại "Nhập mã PIN (còn x lần)" trước mọi thao tác cần PIN ([Page.withPin](../code/host/src/sinhvien/ui/Page.java#L82)) | dòng 10–13 | JCIDE |
| Đổi PIN | `CHANGE_PIN 22` ([387–404](../code/applet/src/sinhvien/StudentCard.java#L387)) | Màn **Mã PIN**: PIN hiện tại, PIN mới ×2 | dòng 21–24 | JCIDE |
| Giới hạn sai | `OwnerPIN(3, 32)` PIN, `(5, 32)` PUK và PIN quản trị ([193–195](../code/applet/src/sinhvien/StudentCard.java#L193)) | Màn **Mã PIN**: chấm tròn số lượt còn lại PIN 3, PUK 5 | dòng 25–29 | JCIDE |
| Mở khóa PIN (thêm) | `UNBLOCK_PIN 23` ([409–429](../code/applet/src/sinhvien/StudentCard.java#L409)) | Màn **Mã PIN** → Quên PIN: PUK + PIN mới | dòng 30–34 | JCIDE |
| Lưu thông tin | `WRITE_OBJ 40` / `READ_OBJ 41` ([553–607](../code/applet/src/sinhvien/StudentCard.java#L553)), 3 ô INFO 480 B, CONTACT 240 B, PHOTO 7 680 B | **Phát hành thẻ** ghi INFO + CONTACT (+ảnh); **Thông tin thẻ** đọc, sửa | dòng 14–20 | JCIDE |
| Giao diện | — | 10 màn hình, 4 vai trò, sáng/tối, Nhật ký APDU | UiShots 8/8 (23/11), 14 ảnh | Ảnh chụp với JCIDE |
| Mô tả chức năng | — | [01-de-tai.md](../01-de-tai.md) mục 1–6 | — | Dán mô tả vào Google Sheet (README cũ chưa đánh dấu) |

### 2.2 Mã đã vượt Lần 1: nói thế nào

Nhóm viết thẳng bản cuối của applet, nên thông tin **đã được mã hóa AES** và thẻ **đã có cặp khóa RSA**. Khi trình bày Lần 1:

- Tập trung vào PIN và lưu thông tin (đúng yêu cầu); nói ngắn: "phần mã hóa AES và xác thực RSA đã cài, nhóm trình bày chi tiết ở Lần 2".
- **Đừng** nói "chưa làm mã hóa": cô có thể hỏi ngay "đọc EEPROM có thấy họ tên không" hoặc "khóa AES lấy ở đâu". Ai đứng trình bày phải trả lời được câu 39–43 của [05](../05-on-tap-van-dap.md#k-thiết-kế-của-đề-tài-chắc-chắn-bị-hỏi) và mục 3 của [lan-2.md](lan-2.md).
- Phần mềm hiện **bắt buộc xác thực RSA** trước khi cho nhập PIN (mục 3.3), nên dù Lần 1 không chấm RSA, demo vẫn chạy qua RSA và CSDL.

### 2.3 Phân công thực tế (cần chốt)

[06 mục 3](../06-ap-dung-kinh-nghiem-phan-cong.md#3-phân-công-đề-xuất-nhóm-chốt-lại) mới là **đề xuất**; các file `th/` còn để trống "Người phụ trách". Trong git, mọi commit đứng tên Thu. Trước buổi Lần 1:

| Người (đề xuất) | Phần | Phần của Lần 1 phải tự giải thích được |
|---|---|---|
| Vũ Thị Hoài Thu | Phần mềm máy tính (giao diện, CSDL, video) | Màn hình, chuỗi chặn khi cắm thẻ, `CardClient`, Nhật ký APDU |
| Phạm Như Ngọc | Applet phần nền (khung, PIN, bền/tạm, ví, install/phát hành) | `install` + tham số, `INIT_CARD`, `VERIFY_PIN`, `CHANGE_PIN`, `OwnerPIN`, `deselect`, `WRITE_OBJ`/`READ_OBJ` |
| Nguyễn Thị Phương Thảo | Applet bảo mật (băm PIN, AES, RSA, ảnh, bộ test) | Băm PIN có salt, vì sao không lưu PIN rõ, DEK/KEK ở mức ý tưởng |

Cô hỏi bất kỳ ai: mỗi người đọc hết [mục 7](#7-phân-tích-chuyên-sâu-từng-chức-năng-lần-1) và [mục 9](#9-câu-hỏi-lần-1-và-trả-lời).

## 3. Cấu hình

### 3.1 JCIDE (applet đề tài)

Đã làm cho `StudentCard` trên JCIDE **7.3.0.0** ngày 02/12 tối; các bước dưới đây đúng với bản đó. Nhanh nhất là chạy `.\bao-cao\cong-cu\jcide-thesinhvien.ps1 -Mo` (tạo dự án, đặt đúng AID, tham số cài đặt và encoding UTF-8), rồi làm bước 6, 5, 8 như dưới. Chi tiết cài đặt: [cai-dat-cau-hinh.md](cai-dat-cau-hinh.md).

1. **Tạo project**: `File → New → Project`, tên `TheSinhVien`, thư mục `C:\workspace\TheSinhVien`.
2. **Package** `sinhvien`, Package AID `4B 4D 41 53 56 01` ("KMASV" + 01).
3. **Applet** lớp `StudentCard`, Applet AID `4B 4D 41 53 56 01 01`. Sai AID: chuột phải → `Change AID`.
4. **Chép mã** [StudentCard.java](../code/applet/src/sinhvien/StudentCard.java) vào lớp `StudentCard`.
   - File có **111 dòng chú thích tiếng Việt có dấu**. JCIDE biên dịch bằng bảng mã `windows-1252`: mình thử đúng cách đó, ra **46 cảnh báo** `unmappable character`, vẫn ra `.class` (không phải lỗi). Trong JCIDE chú thích sẽ hiện chữ vỡ. Muốn sạch: dùng bản chú thích không dấu (bài thực hành đã làm như vậy).
5. **Build** (F7). Khung Output phải có `conversion completed with 0 errors and 0 warnings` (dòng này nói về bộ chuyển đổi; cảnh báo của `javac` ở bước 4 có thể in phía trên).
6. **Bật PC/SC**: `Tool → IDE Options → Run/Debug → Configuration`

   | Mục | Đặt |
   |---|---|
   | Enable PCSC Interface | **đánh dấu**. Bản 7.3 tự bỏ dấu mỗi lần mở lại JCIDE: kiểm lại mỗi lần |
   | Server IP | `127.0.0.1` |
   | Used Port | không đánh dấu |
   | JCVM Started by IDE | đánh dấu (bản 7.3 không có mục này: bỏ qua) |

7. **Tham số cài đặt**: `Debug → Run or Debug Configuration → Package Upload`, chọn dòng `StudentCard` → **Edit**

   | Ô | Giá trị | Ghi chú |
   |---|---|---|
   | Instance AID | `4B 4D 41 53 56 01 01` | trùng `card.aid` của phần mềm |
   | Application Specific Parameters | `38 37 36 35 34 33 32 31` | = chuỗi `87654321`, PIN quản trị. **Để trống thì applet từ chối cài** (F-01) |
   | (tùy chọn) có PUK quản trị | `38 37 36 35 34 33 32 31 00 38 37 36 35 34 33 32 31 30 39 38 37` | `87654321` · `00` · `876543210987`; để khôi phục khi PIN quản trị bị khóa |

8. **Run** (Ctrl+F8). Đợi Debug Shell in `You can send apdu with PC/SC interface now`. Các dòng `6A 82`, `6A 86` ở giữa là lệnh dò của JCIDE, bình thường.
9. Không bấm X cửa sổ `solution:<tên>` (cầu nối thẻ sẽ thoát). Mỗi lần **Run lại = cài lại applet = thẻ trắng**.

### 3.2 Phần mềm máy tính

Sửa [code/host/app.local.properties](../code/host/app.local.properties) (file này không vào git; có mật khẩu `sa`):

```properties
card.mode=pcsc
card.reader=JAVACOS Virtual
card.protocol=T=0
card.aid=4B 4D 41 53 56 01 01
```

Trước 02/12 file để `card.mode=jcardsim` (thẻ giả lập chạy trong phần mềm); từ 02/12 máy chạy báo cáo đặt `pcsc`. `db.url` đã kiểm hai cách: `localhost\\SQLEXPRESS` (qua SQL Browser, máy chạy hôm nay) và `localhost:1433` (mặc định trong `app.properties`, cần đặt cổng cố định), xem [cai-dat-cau-hinh.md mục 3.2](cai-dat-cau-hinh.md#32-sql-server-express). `card.protocol=T=0` đã kiểm đúng.

Chạy: `code\host\chay-phan-mem.cmd` (chỉ cần JDK), hoặc NetBeans theo [04 mục 4](../04-moi-truong-cau-hinh.md#4-cấu-hình-project-netbeans) (Main class `sinhvien.ui.App`, đối số `app.properties`, Encoding UTF-8, 4 jar trong `code\host\lib`).

### 3.3 CSDL: Lần 1 không chấm nhưng vẫn phải chạy

Phần mềm cần CSDL ở 3 chỗ ngay trong luồng Lần 1:

| Chỗ | Vì sao |
|---|---|
| Đăng nhập `admin / admin@123` | Tài khoản nằm ở bảng `nguoi_dung` |
| Phát hành thẻ | Lưu hồ sơ `sinh_vien` + khóa công khai `the` |
| Mọi màn cần PIN (Thông tin thẻ, Mã PIN) | `Page.withPin` gọi `requireGenuine()`: thẻ phải qua xác thực RSA bằng khóa lưu trong CSDL |

Máy này: dịch vụ `MSSQL$SQLEXPRESS` đang chạy (kiểm 02/12). Máy khác chưa có SQL Server: tạm dùng SQLite (`db.url=jdbc:sqlite:the_sinh_vien.db`, xem `app.local.properties.bak-sqlite`), nói rõ với cô là Lần 3 mới dùng SQL Server.

### 3.4 Kiểm nhanh sau khi cấu hình

1. Trong Debug Shell của JCIDE:

   ```text
   /select 4B4D4153560101
   /send B010000000
   ```

   Thẻ vừa cài phải trả `00 03 05 00 00 00 00 00 00 00 00 90 00`: BLANK, PIN còn 3, PUK còn 5, chưa có mã SV. (Thêm byte `00` cuối làm Le cho chắc; bài thực hành trên JCIDE đều gửi kèm Le.)
2. Chạy cả kịch bản Lần 1 bằng công cụ bài thực hành (thẻ phải **trắng**, vừa Run):

   ```powershell
   cd D:\sbc\smart\thuc-hanh
   .\chay.cmd --pcsc=JAVACOS ..\bao-cao\kich-ban\lan1-jcide.apdu
   ```

   Mong đợi `38 đạt, 0 sai`. PyApduTool nếu đang mở phải **Disconnect** trước. Xong thì Shift+F5, Ctrl+F8 để có thẻ trắng lại cho phần mềm.
3. Ghi kết quả vào [kiem-tra-02-12.md mục 6](kiem-tra-02-12.md#6-nhật-ký-chạy-trên-jcide).

### 3.5 Checklist trước buổi

| Khi | Việc |
|---|---|
| Hôm trước | Mục 3.4 đạt trên máy mang đi; demo mục 5 chạy trót lọt 2 lần; mỗi người tự trả lời 20 câu ngẫu nhiên ở mục 9 |
| Hôm trước | Chuẩn bị dữ liệu mẫu (mã SV, họ tên, quê quán) không dấu và có dấu, ảnh ≤ 7,6 KB (không bắt buộc ở Lần 1) |
| 30 phút trước | SQL Server chạy (`sc query MSSQL$SQLEXPRESS` → RUNNING); mở JCIDE, kiểm **Enable PCSC Interface**, Build, Run |
| 10 phút trước | Mở phần mềm, đăng nhập, bấm Kết nối thẻ thấy chip vàng "Thẻ trắng – chưa phát hành"; mở khung Nhật ký APDU (nút ⌨) |
| Ngay trước demo | Không mở PyApduTool cùng lúc; phóng chữ (`ui.fontSize=16`) nếu chiếu máy chiếu |

## 4. Kịch bản trình bày (khoảng 10–12 phút)

| Phút | Nội dung | Đưa lên màn hình | Nguồn |
|---|---|---|---|
| 0–2 | Bài toán: 5 vấn đề của thẻ giấy/thẻ từ, mục tiêu thẻ sinh viên = định danh + ví + điểm danh | 1 slide | [01 mục 1](../01-de-tai.md#1-bài-toán) |
| 2–4 | Tác nhân và 11 chức năng F1–F11, chức năng nào thuộc mốc nào; ngoài phạm vi | 1 slide bảng | [01 mục 2–3, 6](../01-de-tai.md#3-chức-năng) |
| 4–5 | Kiến trúc: applet trên thẻ ↔ PC/SC ↔ phần mềm Swing ↔ CSDL; nguyên tắc "thẻ quyết định, máy tính hiển thị và ghi sổ" | 1 slide sơ đồ | [03 mục 1](../03-thiet-ke.md#1-kiến-trúc-tổng-thể) |
| 5–7 | Thiết kế phần Lần 1: dữ liệu trên thẻ, bảng lệnh APDU Lần 1, PIN (băm + giới hạn 3/5/5 + PUK), máy trạng thái BLANK → ACTIVE → LOCKED | 2 slide | [03 mục 2–4](../03-thiet-ke.md#2-bộ-nhớ-trên-thẻ), mục 7 file này |
| 7–11 | **Demo** trên phần mềm nối JCIDE (mục 5), bật Nhật ký APDU | phần mềm | mục 5 |
| 11–12 | Đã có thêm (AES, RSA) và kế hoạch Lần 2, Lần 3 | 1 slide | [README mục 4](README.md#4-việc-còn-lại-theo-đợt) |

Cô không yêu cầu slide cho Lần 1; 6–7 slide ngắn giúp trình bày gọn và dùng lại được cho Lần 3.

## 5. Kịch bản demo trên phần mềm

Chuẩn bị: JCIDE đã Run (thẻ trắng), SQL Server chạy, phần mềm `card.mode=pcsc`, khung Nhật ký APDU đang mở.

| # | Thao tác | Thấy gì | APDU trong Nhật ký | Chứng minh ý |
|---|---|---|---|---|
| 1 | Đăng nhập `admin / admin@123` | Thanh bên đủ 10 màn | — | Giao diện |
| 2 | **Kết nối thẻ** | Chip vàng "Thẻ trắng – chưa phát hành" | `00 A4 04 00 07 4B…01` → `90 00`; `B0 10` → `00 03 05 …` | Thẻ trắng |
| 3 | **Phát hành thẻ**: "Điền dữ liệu mẫu", PIN `123456`, PUK sinh tự động, PIN quản trị `87654321`, bỏ ảnh nếu muốn, Phát hành | 7 bước có dấu tick, hộp thoại in PUK + modulus | `B0 10`, `B0 20` (PIN che), `B0 30` (chờ sinh RSA), `B0 31` ×2, `B0 21`, `B0 40 01 00…`, `B0 40 02 00…`, `B0 10`, `B0 32` | **Tạo PIN, khởi tạo thẻ, lưu thông tin** |
| 4 | **Rút thẻ** → **Kết nối thẻ** | Chip xanh "CT070254 · Thẻ thật" | `SELECT`, `B0 10`, `B0 32` | Thẻ giữ dữ liệu sau khi rút |
| 5 | **Thông tin thẻ** → Đọc thẻ → nhập PIN **sai** `000000` | "Sai mã, còn 2 lần thử" | `B0 21` → `63 C2` | **Kiểm PIN** |
| 6 | Đọc thẻ → nhập PIN đúng | Họ tên, ngày sinh, lớp, quê quán… hiện ra; chip thêm "Đã nhập PIN" | `B0 21` → `90 00`; làm mới chip (`B0 10`, `B0 32`); `B0 10`; `B0 41 01 00`, `B0 41 02 00` | **Lưu thông tin lên thẻ** (đọc lại) |
| 7 | Sửa **Quê quán** → Lưu; Rút thẻ, cắm lại, Đọc thẻ (nhập PIN) | Giá trị mới | `B0 40 02 00 …` | **Thay đổi thông tin** |
| 8 | **Mã PIN** → Đổi PIN `123456` → `654321` | "Đổi PIN thành công. Thông tin trên thẻ vẫn đọc được bằng PIN mới" | `B0 22` → `90 00` | **Đổi PIN** |
| 9 | Rút/cắm, Thông tin thẻ → Đọc thẻ bằng `654321` | Đọc được | `B0 21`, `B0 41` | Đổi PIN không mất dữ liệu |
| 10 | Rút/cắm, Đọc thẻ → nhập sai 3 lần | "còn 2", "còn 1", "Mã đã bị khóa do nhập sai quá số lần"; màn Mã PIN: PIN 0/3 | `63 C2`, `63 C1`, `69 83` | **Giới hạn số lần sai** |
| 11 | Nhập đúng PIN | Vẫn "đã bị khóa" | `69 83` | Khóa thật, không phải chỉ đếm |
| 12 | **Mã PIN** → Quên PIN: PUK đã in + PIN mới `123456` | "PIN mới đã được đặt, bộ đếm sai về 3. Dữ liệu trên thẻ còn nguyên."; PIN 3/3 | `B0 23` → `90 00` | Mở khóa không mất dữ liệu |
| 13 | Thông tin thẻ → Đọc thẻ bằng `123456` | Thông tin còn nguyên | `B0 21`, `B0 41` | |

Nếu phần mềm trục trặc giữa buổi: chuyển sang mục 6 (gửi APDU trong Debug Shell hoặc bằng công cụ).

## 6. Kịch bản dự phòng bằng APDU

Đây là nội dung [kich-ban/lan1-jcide.apdu](kich-ban/lan1-jcide.apdu). Gõ tay trong Debug Shell thì viết hex liền, ví dụ lệnh 12: `/send B021000006313233343536`.

| # | Lệnh | Kết quả | Giải thích |
|---|---|---|---|
| 1 | `00 A4 04 00 07 4B 4D 41 53 56 01 01` | `90 00` | SELECT applet |
| 2 | `B0 10 00 00 00` | `00 03 05 00 00 00 00 00 00 00 00` `90 00` | GET_STATUS: state 00 BLANK, PIN còn 3, PUK còn 5, cờ 00, 3 độ dài = 0, idLen 0 |
| 3 | `B0 21 00 00 06 31 32 33 34 35 36` | `69 85` | Thẻ trắng chưa có PIN: sai trạng thái |
| 4 | `B0 30 00 00 19 08 "CT070254" 06 "123456" 08 "12345678"` | `69 82` | Chưa đăng nhập quản trị |
| 5 | `B0 20 00 00 08 38 37 36 35 34 33 32 30` | `63 C4` | PIN quản trị sai, còn 4 lần |
| 6 | `B0 20 00 00 08 38 37 36 35 34 33 32 31` | `90 00` | PIN quản trị `87654321` đúng |
| 7 | (lệnh 4) | `90 00` | Phát hành: mã SV, PIN, PUK; thẻ sinh RSA |
| 8 | `B0 10 00 00 00` | `01 03 05 01 00 00 00 00 00 00 08 43 54 30 37 30 32 35 34` `90 00` | ACTIVE, cờ 01 = đã đăng nhập quản trị, mã SV `CT070254` |
| 9 | (lệnh 4) | `69 85` | Phát hành lần 2 bị chặn |
| 10 | `B0 41 02 00 00` | `69 82` | Đọc thông tin khi chưa nhập PIN |
| 11 | `B0 21 00 00 06 30 30 30 30 30 30` | `63 C2` | PIN sai, còn 2 |
| 12 | `B0 21 00 00 06 31 32 33 34 35 36` | `90 00` | PIN đúng, bộ đếm về 3 |
| 13 | `B0 10 00 00 00` | `01 03 05 03 …` | cờ 03 = quản trị + PIN |
| 14 | `B0 40 01 00 20` + 32 byte INFO | `90 00` | Ghi INFO (cần quản trị): TLV `01`=mã SV, `02`=họ tên, đệm `80 00…` |
| 15 | `B0 40 02 00 10 11 06 48 61 20 4E 6F 69 80 00 00 00 00 00 00 00` | `90 00` | Ghi CONTACT: TLV `11` quê quán "Ha Noi" |
| 16–17 | `B0 41 01 00 00`, `B0 41 02 00 00` | đúng bản rõ đã ghi (kể cả đệm) | Thẻ giải mã khi đọc |
| 18 | `B0 10 00 00 00` | `… 00 20 00 10 00 00 …` | Độ dài INFO 32, CONTACT 16, PHOTO 0 |
| 19 | `B0 40 02 00 0A …` (10 byte) | `67 00` | Dữ liệu phải bội 16 (khối AES) |
| 20 | `B0 40 02 01 10 …` | `6B 00` | Khối 1 khi chưa có khối 0 mới: khối phải nối tiếp |
| 21 | `B0 22 00 00 0E 06 "123456" 06 "654321"` | `90 00` | Đổi PIN |
| 22 | `B0 21 … "123456"` | `63 C2` | PIN cũ hết hiệu lực |
| 23–24 | `B0 21 … "654321"`, `B0 41 02 00 00` | `90 00`, dữ liệu cũ | Đổi PIN không mất dữ liệu |
| 25–27 | `B0 21 … "000000"` ×3 | `63 C2`, `63 C1`, `69 83` | Sai lần 3 khóa PIN |
| 28 | `B0 21 … "654321"` | `69 83` | Đúng PIN nhưng đã khóa |
| 29 | `B0 10 00 00 00` | `01 00 05 01 …` | PIN còn 0 lần |
| 30 | `B0 23 00 00 10 08 "12345670" 06 "123456"` | `63 C4` | PUK sai, còn 4 |
| 31 | `B0 23 00 00 10 08 "12345678" 06 "123456"` | `90 00` | PUK đúng, đặt PIN mới |
| 32 | `B0 41 02 00 00` | `69 82` | Mở khóa xong phải nhập PIN mới |
| 33–34 | `B0 21 … "123456"`, `B0 41 01 00 00` | `90 00`, INFO còn nguyên | Dữ liệu không mất |
| 35–36 | SELECT lại, `B0 41 02 00 00` | `90 00`, `69 82` | Chọn lại applet = `deselect()` chạy, phiên PIN mất |
| 37 | `B0 99 00 00 00` | `6D 00` | INS không hỗ trợ |
| 38 | `00 10 00 00 00` | `6E 00` | CLA sai (applet dùng `B0`) |

Cách tự đổi chuỗi sang hex: mỗi ký tự ASCII 1 byte. `0`→`30` … `9`→`39`, `C`→`43`, `T`→`54`. Lc = tổng số byte dữ liệu, ví dụ lệnh 4: 1+8+1+6+1+8 = 25 = `19`.

## 7. Phân tích chuyên sâu từng chức năng Lần 1

### 7.1 Cài applet và tham số cài đặt (TH4)

JCIDE gọi `install(bArray, bOffset, bLength)`; applet chuyển cho hàm tạo ([138](../code/applet/src/sinhvien/StudentCard.java#L138)). Với cấu hình mục 3.1, `bArray` có dạng:

```text
07 4B 4D 41 53 56 01 01 | 00 | 08 38 37 36 35 34 33 32 31
Li  Instance AID (7)     Lc   La  PIN quản trị "87654321"
                          ctrl
```

Thứ tự trong hàm tạo, và vì sao:

| Bước | Dòng | Làm gì | Vì sao |
|---|---|---|---|
| 0 | 142–178 | Đọc và **kiểm** tham số: bỏ qua AID (`Li`), bỏ qua thông tin điều khiển, đọc `La`; tìm byte `00` để tách PIN và PUK quản trị; PIN 4–16, PUK ≥ 12 | Kiểm **trước** khi cấp phát: sai thì ném `6A 80`, chưa có gì được tạo. Không có PIN mặc định (sửa F-01) |
| 1 | 181–216 | Cấp phát **mọi** mảng bền, 3 `OwnerPIN`, mảng tạm `tmp`, khóa AES, bộ băm, bộ mã, `KeyPair` | Bài 4: thiếu bộ nhớ thì hỏng ngay lúc cài, không hỏng giữa lúc dùng |
| 2 | 218–227 | Sinh `salt` ngẫu nhiên 16 byte; lưu PIN quản trị dạng băm | Mỗi thẻ một salt |
| 3 | 229 | `state = BLANK` | |
| 4 | 232–237 | `register(...)` với Instance AID (hoặc `register()` nếu `Li = 0`) | Đặt **cuối**: lỗi ở trên thì applet chưa đăng ký, JCRE dọn sạch |

### 7.2 Khởi tạo thẻ: `INIT_CARD 30` ([447–493](../code/applet/src/sinhvien/StudentCard.java#L447))

Dữ liệu: `[Lid][mã SV][Lpin][PIN][Lpuk][PUK]`, ví dụ `08 "CT070254" 06 "123456" 08 "12345678"`.

1. `requireState(BLANK)`: thẻ đã phát hành → `69 85`.
2. `requireAdmin()`: chưa `VERIFY_ADMIN` → `69 82`.
3. Tách 3 trường LV, kiểm biên (`lvValue`, [827](../code/applet/src/sinhvien/StudentCard.java#L827)): mã SV 1–16 byte, PIN/PUK 4–16 byte, không vượt `Lc`.
4. Chép mã SV vào `cardId` (lưu **rõ**, vì phần mềm cần nó để tra khóa công khai trước khi có PIN).
5. Sinh DEK ngẫu nhiên, bọc bằng KEK(PIN) và KEK(PUK) (phần Lần 2).
6. Lưu băm PIN, băm PUK vào `OwnerPIN` (`setSecret`).
7. `rsaPair.genKeyPair()`: sinh RSA-1024 trên thẻ (chậm nhất, vài giây trên thẻ thật).
8. Đặt số dư, bộ đếm, nhật ký, độ dài 3 ô về 0; xóa `tmp`.
9. `state = ACTIVE` **sau cùng** ([492](../code/applet/src/sinhvien/StudentCard.java#L492)): mất điện giữa chừng thì thẻ vẫn BLANK, phát hành lại được.

Phần mềm ([IssueCardPage.issueOnCard](../code/host/src/sinhvien/ui/IssueCardPage.java#L304)) gọi theo 7 bước: `GET_STATUS` (phải BLANK) → `VERIFY_ADMIN` → `INIT_CARD` → `GET_PUBKEY` → lưu CSDL (`sinh_vien`, `the`) → `VERIFY_PIN` (PIN ban đầu) → `WRITE_OBJ` INFO, CONTACT, (ảnh) → `refresh()` + xác thực RSA.

### 7.3 Tạo PIN: lưu dạng băm

```text
giá trị trong OwnerPIN = SHA-256( 'P' ‖ salt(16) ‖ PIN )     (thẻ không có SHA-256 thì dùng SHA-1)
```

- `setSecret` ([759](../code/applet/src/sinhvien/StudentCard.java#L759)) gọi `hashSecret` rồi `OwnerPIN.update(băm, 0, 32)`. `OwnerPIN` được tạo với độ dài tối đa 32 = cỡ bản băm, không phải cỡ PIN.
- Thẻ **không lưu PIN**; SimTest có kịch bản soi bộ nhớ: không có chuỗi `123456`, `OwnerPIN` chỉ giữ 32 byte băm.
- `salt` riêng từng thẻ → hai thẻ cùng PIN `123456` có giá trị băm khác nhau.
- Tiền tố `'P'` (kiểm PIN) khác `'K'` (sinh khóa AES): biết giá trị kiểm PIN cũng không suy ra được khóa dữ liệu.

### 7.4 Kiểm PIN: `VERIFY_PIN 21` ([371–381](../code/applet/src/sinhvien/StudentCard.java#L371))

```text
VERIFY_PIN(PIN)
 ├─ requireState(ACTIVE)                      thẻ trắng → 69 85
 ├─ checkLen 4..16                            sai độ dài → 67 00
 ├─ checkSecret(pin, …)                       dòng 765
 │    ├─ còn 0 lượt? → 69 83 (không băm, không thử)
 │    ├─ băm 'P'‖salt‖PIN
 │    └─ OwnerPIN.check(): GIẢM bộ đếm trước, so sánh, đúng thì đặt lại về 3 + bật cờ "đã xác thực"
 ├─ sai → throwWrongSecret: còn x>0 lượt → 63 Cx ; còn 0 → 69 83
 └─ đúng → loadKek(PIN) → unwrapDek: DEK vào khóa tạm (RAM) → phiên mở
```

**Phiên PIN** = cờ "đã xác thực" của `OwnerPIN` **và** DEK đã nạp (`requireSession`, [856](../code/applet/src/sinhvien/StudentCard.java#L856)). Phiên mất khi:

| Sự kiện | Ai xóa | Đã kiểm |
|---|---|---|
| Chọn applet khác, hoặc chọn lại chính applet này | `deselect()` ([250](../code/applet/src/sinhvien/StudentCard.java#L250)): `pin.reset()`, `dek.clearKey()` | Giả lập: lệnh 35–36 |
| Rút thẻ / reset nguồn | JCRE: cờ `OwnerPIN` và khóa `TRANSIENT_DESELECT` nằm trong RAM | **Không kiểm được trên jCardSim** (SIM-02), phải thử trên JCIDE |
| Đổi PIN / mở khóa PUK | `update()` bỏ cờ; `unblockPin` xóa DEK | lệnh 21, 32 |

Vì sao bộ đếm sai phải là đối tượng **bền** và giảm **trước** khi so: nếu nằm trong RAM hoặc giảm sau, kẻ gian rút thẻ đúng lúc biết sai là không bị đếm → dò vô hạn. `OwnerPIN` làm sẵn, và cập nhật bộ đếm **không tham gia giao dịch** (abort cũng không hoàn tác được).

### 7.5 Đổi PIN: `CHANGE_PIN 22` ([387–404](../code/applet/src/sinhvien/StudentCard.java#L387), [431–441](../code/applet/src/sinhvien/StudentCard.java#L431))

Dữ liệu `[Lold][PIN cũ][Lnew][PIN mới]`.

1. Kiểm PIN cũ (`checkSecret`, sai → `63 Cx` như mục 7.4). PIN cũ nằm ngay trong lệnh, không dựa vào phiên trước.
2. KEK(PIN cũ) → mở DEK.
3. KEK(PIN mới) → bọc DEK → `tmp`; băm PIN mới → `tmp`.
4. `beginTransaction` → ghi `dekByPin` mới + `pin.update(băm mới)` → `commitTransaction`.
5. Kiểm lại PIN mới để phiên tiếp tục (vì `update()` bỏ cờ đã xác thực).

Vì sao giao dịch: nếu mất điện sau khi ghi `dekByPin` mới mà chưa đổi băm PIN, thẻ còn "PIN cũ để kiểm" nhưng "DEK bọc bằng PIN mới": không mở được dữ liệu bằng PIN nào. Giao dịch bảo đảm hai thay đổi cùng còn hoặc cùng mất.

Vì sao đổi PIN **không phải mã lại dữ liệu**: dữ liệu mã bằng DEK, DEK không đổi; chỉ lớp bọc DEK đổi (16 byte).

### 7.6 Giới hạn số lần sai và các trạng thái khóa

| Bí mật | Số lần | Hết lượt thì | Mở lại bằng | Dữ liệu |
|---|---|---|---|---|
| PIN sinh viên | 3 (`PIN_TRY_LIMIT`, [60](../code/applet/src/sinhvien/StudentCard.java#L60)) | PIN khóa (`69 83`) | `UNBLOCK_PIN 23` với PUK | còn nguyên |
| PUK sinh viên | 5 | **thẻ chuyển LOCKED** ([419–421](../code/applet/src/sinhvien/StudentCard.java#L419)); SELECT trả `64 00` | Quản trị `SET_LOCK 00` (PUK về 5 lượt) | còn nguyên |
| PIN quản trị | 5 | không làm được thao tác quản trị | `UNBLOCK_ADMIN 24` bằng PUK quản trị (nếu lúc cài có nạp) | còn nguyên |
| PUK quản trị | không đếm | — | — | dài ≥ 12 ký tự thay cho bộ đếm (F-02) |

Máy trạng thái:

```text
            cài applet (tham số PIN QT)            SET_LOCK 01 (QT)
 (chưa có) ───────────────────────▶ BLANK ──INIT_CARD (QT)──▶ ACTIVE ◀────────────▶ LOCKED
                                                                    SET_LOCK 00 (QT)   ▲
 Trong ACTIVE, PIN có trạng thái riêng:                                                │ PUK sai lần 5
   chưa xác thực ──VERIFY_PIN đúng──▶ đã xác thực + DEK mở ──deselect/reset──▶ chưa xác thực
   sai 3 lần ──▶ PIN khóa ──UNBLOCK_PIN (PUK đúng)──▶ PIN mới, còn 3 lượt ─────────────┘
```

Khi thẻ LOCKED, `process` ([274](../code/applet/src/sinhvien/StudentCard.java#L274)) chỉ cho `GET_STATUS`, `VERIFY_ADMIN`, `UNBLOCK_ADMIN`, `SET_LOCK`; lệnh khác trả `64 00`. Mã `64 00` lấy theo hàm `connectCard()` trong tài liệu kết nối của cô.

### 7.7 Lưu thông tin lên thẻ

**Phía phần mềm** ([CardClient.writeObject](../code/host/src/sinhvien/host/CardClient.java)):

```text
Map{01:"CT070254", 02:"Vũ Thị Hoài Thu", …}
  → ProfileTlv.encode: [tag][độ dài][UTF-8]…        (tiếng Việt có dấu giữ nguyên)
  → CardCrypto.pad: thêm 80 rồi 00… cho đủ bội 16   (ISO/IEC 9797-1 cách 2)
  → chia khối 240 byte → WRITE_OBJ P1 = ô, P2 = số khối 0, 1, 2…
```

**Phía thẻ** (`writeObj`, [553–583](../code/applet/src/sinhvien/StudentCard.java#L553)):

| Bước | Kiểm / làm | Sai thì |
|---|---|---|
| 1 | Thẻ ACTIVE, phiên PIN mở | `69 85` / `69 82` |
| 2 | P1 là ô hợp lệ (01, 02, 03) | `6A 86` |
| 3 | Ô INFO (01) và PHOTO (03) **cần thêm PIN quản trị**; CONTACT (02) chỉ cần PIN | `69 82` |
| 4 | Độ dài 1–240, bội 16 | `67 00` |
| 5 | Khối 0: đặt lại độ dài, sinh IV gốc mới. Khối sau: phải nối đúng chỗ đã ghi | `6B 00` |
| 6 | Không vượt dung lượng ô | `67 00` |
| 7 | Mã AES-CBC bằng DEK (IV = IV gốc XOR số khối), chép vào mảng bền, **rồi** mới cập nhật độ dài | |

**Đọc** (`readObj`, [588–607](../code/applet/src/sinhvien/StudentCard.java#L588)): phần mềm lấy độ dài từ `GET_STATUS`, gửi `READ_OBJ` từng khối, thẻ giải mã trả bản rõ (còn đệm), phần mềm bỏ đệm và giải TLV.

| Ô | Mã | Dung lượng | Ai ghi | Trường |
|---|---|---|---|---|
| INFO | `01` | 480 byte (2 khối) | quản trị | mã SV, họ tên, ngày sinh, giới tính, lớp, khoa/ngành, khóa học, hạn thẻ |
| CONTACT | `02` | 240 byte (1 khối) | sinh viên (PIN) | quê quán, SĐT, email |
| PHOTO | `03` | 7 680 byte (32 khối) | quản trị | ảnh JPEG ≤ 7,6 KB |
| `cardId` | — | 16 byte, **rõ** | lúc phát hành | mã SV |

Phần mềm còn ghi một bản hồ sơ vào bảng `sinh_vien` (để phát hành lại thẻ). Mã hóa trên thẻ là để bảo vệ khi **mất thẻ**; CSDL nằm ở máy chủ có phân quyền.

### 7.8 Giao diện

| Màn hình | Dùng ở Lần 1 | Ảnh |
|---|---|---|
| Đăng nhập (3 tài khoản mẫu + chế độ Sinh viên dùng thẻ) | có | [00](../images/giao-dien/00-dang-nhap.png) |
| Tổng quan | giới thiệu | [01](../images/giao-dien/01-tong-quan.png) |
| Phát hành thẻ (7 bước có dấu tick) | **chính** | [02](../images/giao-dien/02-phat-hanh-the.png) |
| Thông tin thẻ (đọc / sửa) | **chính** | [04](../images/giao-dien/04-thong-tin-the.png) |
| Mã PIN (lượt còn lại, đổi PIN, PUK) | **chính** | [05](../images/giao-dien/05-ma-pin.png) |
| Nhật ký APDU (che PIN) | **chính** | [11](../images/giao-dien/11-nhat-ky-apdu.png) |
| Giao diện tối | phụ | [12](../images/giao-dien/12-giao-dien-toi.png) |
| Sinh viên & thẻ, Ví, Thu ngân, Điểm danh, Bảo mật, Thống kê | nhắc qua, demo ở Lần 2–3 | 03, 06–10 |

Kiến trúc phần mềm: màn hình chỉ gọi `CardClient` (mỗi lệnh APDU = 1 hàm) và `CardRepository` (SQL); việc chậm chạy trong `Task` (SwingWorker) nên giao diện không đơ; `CardSession` giữ trạng thái thẻ dùng chung và chạy chuỗi chặn `SELECT → GET_STATUS → khóa CSDL → AUTH_CARD` mỗi lần cắm thẻ. Chi tiết: [luong.md](luong.md).

## 8. Rủi ro tại buổi và cách xử lý

| Hiện tượng | Nguyên nhân | Xử lý tại chỗ |
|---|---|---|
| Build JCIDE báo cảnh báo `unmappable character` | Chú thích có dấu, JCIDE đọc `windows-1252` | Không ảnh hưởng chạy; nói rõ nếu cô hỏi. Tốt nhất dùng bản không dấu |
| JCIDE báo lỗi cài đặt khi Run | Quên **Application Specific Parameters** hoặc PIN quản trị < 4 / > 16 ký tự | Điền `38 37 36 35 34 33 32 31` (mục 3.1 bước 7) |
| `No card present`, không có dòng "You can send apdu…" | **Enable PCSC Interface** bị bỏ dấu | Shift+F5, đánh dấu lại, Ctrl+F8 |
| Phần mềm: "Thẻ không có applet thẻ sinh viên (6A82)" | AID lệch | `card.aid` = Instance AID |
| Phần mềm: không thấy đầu đọc | JCIDE chưa Run / `card.reader` sai / PyApduTool giữ thẻ | Run; `card.reader=JAVACOS`; Disconnect PyApduTool |
| Chip đỏ "Không xác thực được" sau khi Run lại JCIDE | Thẻ mới, khóa RSA mới, CSDL còn khóa cũ | Phát hành lại (màn Phát hành tự thu hồi khóa cũ) |
| Phát hành báo "Thẻ này đã phát hành…" | Thẻ chưa trắng | Run lại JCIDE |
| Bấm Phát hành phải chờ vài giây | Sinh RSA-1024 trên thẻ | Bình thường; header ghi "Đang phát hành thẻ…" |
| Đăng nhập báo không kết nối được CSDL | SQL Server dừng | `services.msc` → SQL Server (SQLEXPRESS) → Start |
| Ghi ảnh lỗi `67 00` hoặc khối lệch | Bộ đệm APDU của thẻ ảo có thể < 245 byte (chưa kiểm, xem [kiem-tra mục 4](kiem-tra-02-12.md#4-rủi-ro-mới-tìm-hôm-nay)) | Lần 1 phát hành **không ảnh**; thông tin chữ < 240 byte đi trong 1 khối nhỏ |

## 9. Câu hỏi Lần 1 và trả lời

Câu có ★ là câu gần như chắc chắn bị hỏi. Số trong ngoặc `[05-xx]` là câu cùng ý ở [05-on-tap-van-dap.md](../05-on-tap-van-dap.md).

### A. Bài toán và ý tưởng

1. ★ **Bài toán của nhóm là gì?** Thẻ sinh viên vừa định danh, vừa ví trong trường, vừa điểm danh. Giải 5 vấn đề: thẻ thường dễ đọc trộm → mã hóa + PIN; thẻ giả → RSA; thanh toán phải an toàn → PIN mỗi giao dịch + biên nhận ký; điểm danh hộ → thẻ ký; mất thẻ / quên PIN → khóa từ xa, PUK không mất dữ liệu.
2. **Ai dùng hệ thống?** Sinh viên (xem, đổi PIN, sửa liên lạc), phòng Đào tạo (phát hành, sửa học vụ, khóa thẻ), thu ngân (nạp, thanh toán), giảng viên (điểm danh). Một phần mềm, đăng nhập theo vai trò.
3. **Thông tin nào lưu trên thẻ, vì sao?** Mã SV (rõ), INFO học vụ, CONTACT liên lạc, ảnh (mã hóa), băm PIN/PUK/PIN quản trị, khóa, số dư, nhật ký 10 bản ghi. Trường khớp đề mẫu (mã, họ tên, ngày sinh, quê quán, ảnh).
4. **Khác đề mẫu thẻ bệnh nhân ở đâu?** Thêm điểm danh (thẻ ký chống điểm danh hộ), phân quyền học vụ / liên lạc, PUK, khóa thẻ khi báo mất.
5. **Cái gì ngoài phạm vi?** NFC/điện thoại, đồng hồ trên thẻ, mượn sách, ký túc xá ([01 mục 6](../01-de-tai.md#6-ngoài-phạm-vi-nói-rõ-trong-báo-cáo-để-không-bị-hỏi-vặn)).
6. **Vì sao tiền tính theo nghìn đồng, kiểu `short`?** Java Card 2.2.2 không bảo đảm có `int`; `short` tối đa 32 767 → trần 30 000 nghìn = 30 triệu. [05-14]

### B. APDU, applet, JCIDE

7. ★ **Cấu trúc APDU lệnh và phản hồi?** `CLA INS P1 P2 [Lc Data] [Le]` / `[Data] SW1 SW2`. [05-4]
8. **CLA của nhóm là gì, sao SELECT lại là `00`?** Lệnh của applet dùng `B0` (giống ví dụ kết nối của cô); SELECT là lệnh chuẩn ISO do JCRE xử lý, CLA `00`.
9. ★ **Nhóm dùng APDU thường hay mở rộng?** **Thường**, T=0. Dữ liệu dài (ảnh) chia khối 240 byte, `P2` là số khối. Không `implements ExtendedLength`.
10. **APDU thường khác mở rộng thế nào?** Lc 1 byte (≤ 255) / 3 byte `00 hh ll` (≤ 65 535); Le 1 byte (`00` = 256) / 2–3 byte; dữ liệu bắt đầu ở byte 5 / byte 7 (`getOffsetCdata`); mở rộng cần `ExtendedLength`, Java Card ≥ 2.2.2, nên T=1, nhận bằng vòng `receiveBytes`.
11. **Vì sao không dùng APDU mở rộng?** Chạy được T=0 như cấu hình của cô; rút thẻ giữa chừng khối đã ghi vẫn đúng; không phụ thuộc thẻ có hỗ trợ mở rộng không; một lệnh 40/41 dùng chung cho chữ và ảnh ([th7 mục 2](../th/th7-apdu-mo-rong-anh.md#2-áp-dụng-vào-đề-tài-hai-cách-chọn-cách-1)).
12. **Vì sao khối 240 byte?** 15 khối AES 16 byte, vừa dưới 255.
13. **T=0 và T=1?** T=0 truyền theo byte, dữ liệu trả về lấy bằng GET RESPONSE `61 xx` (thư viện `javax.smartcardio` tự làm); T=1 theo khối. [05-6]
14. ★ **`63 Cx`, `69 83`, `69 82`, `69 85`, `6A 82`, `6D 00`, `6E 00`, `67 00`, `6B 00`, `64 00`?** Sai mã còn x lần / đã khóa / chưa xác thực / sai trạng thái / không thấy applet / sai INS / sai CLA / sai độ dài / sai P1P2 / thẻ bị khóa.
15. **AID là gì? Nhóm đặt AID thế nào?** 5–16 byte = RID 5 byte + PIX. Package `4B 4D 41 53 56 01` = "KMASV" + 01; applet thêm `01`. [05-11]
16. **`process()` của nhóm làm gì đầu tiên?** Nếu đang SELECT: thẻ LOCKED thì trả `64 00`, không thì thôi. Sau đó kiểm CLA, chặn lệnh khi LOCKED, rồi `switch` theo INS ([259–300](../code/applet/src/sinhvien/StudentCard.java#L259)).
17. **Các bước làm ra applet và chạy trên JCIDE?** Viết Java → `javac -source 1.5` → bộ chuyển đổi ra CAP → nạp, cài (tham số) → Run thẻ ảo → gửi APDU qua PC/SC. [05-8]
18. **Vì sao mã applet không dùng `int`, `String`, `@Override`?** Java Card 2.2.2 / `-source 1.5`; phép cộng phải ép `(short)`. [05-12, 05-13]

### C. PIN

19. ★ **Tạo PIN ở đâu, lúc nào?** Trong `INIT_CARD` khi phát hành; PIN ban đầu do phòng Đào tạo nhập, PUK sinh ngẫu nhiên in cho sinh viên.
20. ★ **PIN lưu trên thẻ thế nào? Có đọc ra được không?** Băm `SHA-256('P' ‖ salt ‖ PIN)` trong `OwnerPIN`; không có lệnh đọc, chỉ so sánh. [05-39]
21. **Vì sao cần salt?** Hai thẻ cùng PIN có băm khác nhau; không dùng được bảng băm tính sẵn cho mọi thẻ.
22. ★ **Giới hạn 3 lần làm thế nào? Chỉ dòng mã.** `new OwnerPIN(PIN_TRY_LIMIT, HASH_MAX)`, `PIN_TRY_LIMIT = 3` ([60](../code/applet/src/sinhvien/StudentCard.java#L60), [193](../code/applet/src/sinhvien/StudentCard.java#L193)). [05-54]
23. ★ **Bộ đếm sai lưu ở đâu? Rút thẻ có reset không?** Bền (EEPROM), trong `OwnerPIN`; rút thẻ không mất. Để trong RAM thì reset là dò vô hạn. [05-21]
24. **Vì sao giảm bộ đếm trước khi so sánh?** Chống rút thẻ đúng lúc biết sai để né lần đếm. [05-22]
25. **Sai lần 3 thì thẻ trả gì? Nhập đúng sau đó?** `69 83`; đúng cũng vẫn `69 83` (kịch bản lệnh 27–28).
26. **Nhập đúng thì bộ đếm thế nào?** Về lại 3 (`OwnerPIN.check` tự đặt lại).
27. ★ **Quên PIN thì sao? Có mất dữ liệu không?** PUK + PIN mới (`UNBLOCK_PIN 23`) → DEK mở bằng KEK(PUK), bọc lại bằng KEK(PIN mới); dữ liệu còn nguyên. Sai PUK 5 lần → thẻ LOCKED, quản trị mở bằng `SET_LOCK 00`. [05-42]
28. ★ **Đổi PIN có mất dữ liệu không? Vì sao?** Không. Dữ liệu mã bằng DEK, chỉ lớp bọc DEK đổi, ghi trong một giao dịch. [05-41]
29. **Vì sao đổi PIN phải gửi PIN cũ, không dùng phiên đã nhập?** Người cầm thẻ đang mở phiên (sinh viên quên rút) không đổi được PIN nếu không biết PIN cũ.
30. **Phiên PIN mất khi nào?** Chọn applet khác / chọn lại applet (`deselect` gọi `pin.reset()`), rút thẻ (JCRE xóa cờ trong RAM), đổi PIN, mở bằng PUK. [05-60]
31. **Thẻ trả "còn x lần" bằng cách nào?** `SW = 63C0 | getTriesRemaining()`; phần mềm đọc 4 bit cuối (`CardSwException.triesLeft`).
32. **PIN quản trị lấy ở đâu? Sai 5 lần thì sao?** Từ tham số cài đặt; sai 5 lần khóa PIN quản trị, mở bằng PUK quản trị nếu lúc cài có nạp (F-02). [05-68]
33. **PIN dài bao nhiêu? Ai kiểm độ dài?** Thẻ nhận 4–16 ký tự; phần mềm bắt 6 số (PIN) / 8 số (PUK) theo `app.properties`.
34. **Thẻ có chặn PIN yếu (`000000`) hoặc PIN trùng PUK không?** Không (F-12); chặn ở phần mềm. Nói thẳng là hạn chế.

### D. Lưu thông tin

35. ★ **Thông tin ghi xuống thẻ theo định dạng gì?** TLV `[tag][độ dài][UTF-8]`, đệm `80 00…` cho đủ bội 16, chia khối 240 byte, lệnh `WRITE_OBJ`.
36. **Thẻ có hiểu từng trường không?** Không; thẻ chỉ mã/giải cả khối. Phần mềm đóng/mở TLV (`ProfileTlv`).
37. **Vì sao có 3 ô INFO, CONTACT, PHOTO?** Phân quyền: sinh viên tự sửa liên lạc; học vụ và ảnh chỉ phòng Đào tạo (cần PIN quản trị).
38. ★ **Sinh viên sửa họ tên được không?** Không: `WRITE_OBJ 01` cần PIN quản trị, thiếu → `69 82` (SimTest có kịch bản).
39. **Vì sao dữ liệu phải bội 16?** AES-CBC không đệm (Java Card 2.2.2 chỉ có NOPAD) nên phần mềm đệm trước.
40. **Rút thẻ giữa lúc ghi thì sao?** `Util.arrayCopy` vào mảng bền là nguyên tử; độ dài chỉ cập nhật **sau** khi ghi xong; khối phải nối tiếp. Khối đã ghi vẫn đúng.
41. **Vì sao mã SV không mã hóa?** In trên mặt thẻ; phần mềm cần nó để tra khóa công khai **trước** khi có PIN. [05-49]
42. **Đọc thông tin cần gì?** Phiên PIN (cờ + DEK); chưa có → `69 82`.
43. **Ghi đè thông tin cũ bị lỗi giữa chừng thì sao?** Khối 0 đặt lại độ dài và IV mới, nên dữ liệu cũ của ô đó mất; nếu vượt dung lượng sẽ bị từ chối nhưng khối 0 đã ghi đè (F-06, đã biết).
44. **Dung lượng thẻ đủ không?** Dữ liệu ≈ 8,8 KB + khóa RSA + mã applet; vừa thẻ JCOP 40 KB; không có ảnh ≈ 1 KB.

### E. Install và khởi tạo thẻ

45. ★ **`install` làm gì? Tham số cài đặt định dạng thế nào?** Tạo thể hiện, `register`. `Li AID Lc ctrl La data`; data = PIN quản trị (hoặc `PIN 00 PUK quản trị`). [05-28, 05-30]
46. **Quên điền tham số trong JCIDE thì sao?** Applet ném `6A 80`, **không cài** (bỏ PIN mặc định `12345678` vì ai cũng biết, F-01).
47. **Vì sao cấp phát hết trong hàm tạo?** Thiếu bộ nhớ thì lỗi ngay lúc cài, không lỗi giữa lúc dùng. [05-29]
48. **Vì sao `register()` để cuối?** Lỗi trước đó thì applet chưa đăng ký, JCRE dọn sạch.
49. **Vì sao `state = ACTIVE` ghi cuối `INIT_CARD`?** Mất điện giữa chừng thì thẻ vẫn BLANK, phát hành lại được.
50. **Phát hành lại thẻ đã phát hành được không?** Không (`69 85`). Phải cài lại applet = thẻ mới; phần mềm thu hồi khóa cũ trong CSDL.
51. **`tmp` là mảng gì, vì sao `CLEAR_ON_RESET`?** Vùng làm việc 240 byte trong RAM; hàm tạo dùng `tmp` để băm PIN quản trị **lúc cài**, khi đó applet chưa được chọn nên mảng `CLEAR_ON_DESELECT` sẽ bị chặn. [05-59]

### F. Giao diện và phần mềm

52. ★ **Phần mềm nói chuyện với thẻ bằng gì?** `javax.smartcardio` qua PC/SC; JCIDE tạo đầu đọc ảo `JAVACOS Virtual Contact Reader 0` khi bật Enable PCSC Interface.
53. **Cắm thẻ vào phần mềm làm gì?** SELECT → GET_STATUS → tra khóa công khai trong CSDL → AUTH_CARD; đạt thì chip xanh "Thẻ thật". [05-61]
54. **Giao diện dùng gì? Có dùng GUI Builder không?** Java Swing + FlatLaf (vẫn là Swing), viết tay; 10 màn hình, sáng/tối.
55. **Sao bấm Phát hành không bị đơ?** Chạy trong `SwingWorker` (lớp `Task`). [05-65]
56. **Màn hình có tự ghép byte APDU không?** Không; gọi `CardClient` (mỗi lệnh 1 hàm) — dễ kiểm thử, một chỗ sửa.
57. **Phân quyền ở phần mềm và ở thẻ khác nhau?** Thẻ kiểm bằng mã (PIN quản trị, PIN chủ thẻ); vai trò Admin/Thu ngân/Giảng viên là của phần mềm (ẩn/hiện màn hình). [05-67]
58. **Chế độ `jcardsim` là gì? Báo cáo có dùng không?** Thẻ giả lập chạy đúng `StudentCard` trong phần mềm để tự thử; báo cáo dùng JCIDE (`pcsc`). [05-66]
59. **Nhật ký APDU có lộ PIN không?** Không với các lệnh `20, 21, 22, 23, 30, 51, 52`: `LoggingChannel` chỉ in 5 byte đầu và ghi "đã che n byte có PIN". (Lệnh `24` chưa được che, nhưng phần mềm chưa có màn hình gọi lệnh này.)

### G. Chỉ vào mã

60. **Chỉ dòng kiểm PIN.** `checkSecret` → `target.check(tmp, OFF_H1, hashLen)` ([770](../code/applet/src/sinhvien/StudentCard.java#L770)).
61. **Chỉ chỗ trả "còn x lần".** `throwWrongSecret` ([775–781](../code/applet/src/sinhvien/StudentCard.java#L775)).
62. **Chỉ chỗ đổi PIN trong giao dịch.** `rewrapDekWithNewPin`: `beginTransaction` … `commitTransaction` ([436–439](../code/applet/src/sinhvien/StudentCard.java#L436)).
63. **Chỉ chỗ chặn sinh viên ghi INFO.** `if (obj != OBJ_CONTACT) requireAdmin();` ([559–561](../code/applet/src/sinhvien/StudentCard.java#L559)).
64. **Muốn tăng số lần sai lên 5?** Đổi `PIN_TRY_LIMIT`, build, cài lại applet. [05-57]
65. **Muốn thêm trường "nơi sinh"?** Thêm tag mới trong `ProfileTlv` + ô trên giao diện (+ cột trong bảng `sinh_vien` nếu muốn lưu CSDL); applet không phải sửa vì chỉ mã cả khối, miễn INFO sau đệm ≤ 480 byte.

### H. Câu phản biện

66. **Băm PIN 1 lần SHA-256 có đủ an toàn không?** Qua đầu đọc: 3 lần sai là khóa. Nếu ai đọc được **toàn bộ EEPROM** thì dò offline PIN 6 số rất nhanh (F-11, đã đo); thẻ thật có phần cứng chống đọc trộm. Hướng sửa: PIN dài hơn, băm lặp. [05-70]
67. **Sao không dùng `OwnerPIN` lưu thẳng PIN cho đơn giản?** Đọc trộm EEPROM sẽ thấy PIN; và đề yêu cầu "mã hóa mã PIN".
68. **jCardSim có chứng minh được rút thẻ mất phiên không?** Không (SIM-02); đường `deselect` đã kiểm, đường reset nguồn phải thử trên JCIDE. [05-73]
69. **Nhóm kiểm thử thế nào?** SimTest 49, UiShots 8, DeepTest 167, DeepTest2 31 + 4 200 thao tác ngẫu nhiên; kịch bản Lần 1 38 lệnh. 0 sai. [05-74]
70. **Ai trong nhóm làm phần này?** Trả lời đúng bảng phân công đã chốt (mục 2.3), và người đó giải thích được dòng mã.
