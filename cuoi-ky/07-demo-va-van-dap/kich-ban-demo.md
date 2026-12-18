# Kịch bản demo 17 phút, bấm giờ từng phút

> Cô yêu cầu: **15–20 phút, không slide, chỉ demo phần mềm**, vừa làm vừa nói. File này là kịch bản để **tập thuộc**. Mỗi bước có: thao tác bấm gì, câu nói gợi ý (1–2 câu), chỗ cô hay ngắt lời, và **kế hoạch B** nếu có chuyện.
>
> Mọi tên nút, tên màn hình, tên hộp thoại dưới đây là **chữ thật trong phần mềm** (đã đối chiếu với code ở `code\host\src\sinhvien\ui\`). Mọi kết quả trong cột "Sẽ thấy" đã được chạy thử ngày 18/12/2026 trên thẻ giả lập jCardSim, **trên cả SQLite lẫn SQL Server** (kết quả giống hệt nhau). **Chưa chạy** trên JCIDE hay thẻ thật ở máy này, xem mục 8.

Quay lại: [README của thư mục 07](README.md) · Phần sau: [45 câu vấn đáp](van-dap-45-cau.md) · [Quiz 40 câu](quiz-on-tap.md)

## 1. Đồng hồ demo

![Hình 1. Đồng hồ demo 20 phút](hinh/h01-dong-ho-demo-20-phut.svg)

| Bước | Bắt đầu | Dài | Nội dung | Ứng với yêu cầu |
|---|---|---|---|---|
| B0 | 0:00 | 0:45 | Mở đầu, đăng nhập quản trị, cắm thẻ trắng | R10 |
| B1 | 0:45 | 1:45 | Phân quyền: 3 vai trò + chế độ sinh viên, ma trận "Bảo mật thẻ" | R1 |
| B2 | 2:30 | 1:45 | Kiểm dữ liệu: sai ngày sinh / SĐT / CCCD / ảnh giả bị chặn, báo **mọi lỗi một lượt** | R2 |
| B3 | 4:15 | 1:45 | Phát hành thẻ bằng PIN mặc định. Số thẻ `KMA-…`. Thẻ ghi ảnh mã hóa | R3, R4, R5, R7 |
| B4 | 6:00 | 2:15 | Dùng thẻ **trước** khi đổi PIN: bị chặn 6986. Đổi PIN lần đầu, rồi dùng được | R3 |
| B5 | 8:15 | 1:45 | Sai PIN 3 lần là khóa. Mở bằng PUK | R9 |
| B6 | 10:00 | 1:45 | Quên cả PUK: admin cấp lại PIN bằng khóa khôi phục, dữ liệu và ảnh còn nguyên | R5 |
| B7 | 11:45 | 1:30 | Xác thực RSA challenge–response. Thẻ giả bị từ chối | R8 |
| B8 | 13:15 | 1:30 | Cấp nhiều thẻ liên tiếp (hàng loạt 2 thẻ) | "demo nhiều thẻ" |
| B9 | 14:45 | 1:15 | Mở CSDL: cột mới, CCCD chỉ ở CSDL, ảnh mã hóa | R4, R5 |
| B10 | 16:00 | 0:45 | Nhật ký APDU: PIN bị che | (an toàn) |
| B11 | 16:45 | 0:30 | Kết: hạn chế thật + hướng làm tiếp | |
| | 17:15 | 2:45 | **Dự phòng** cho cô ngắt lời, phần mềm chậm, gõ nhầm | |

**Nguyên tắc giờ:** nếu tới mốc mà còn dư quá 30 giây thì **cắt** theo mục 6.3, đừng cố làm hết. Cô chấm "hiểu và trả lời được", không chấm số nút bấm.

![Hình 2. Bản đồ yêu cầu của cô và bước demo](hinh/h02-yeu-cau-co-sang-buoc-demo.svg)

## 2. Chuẩn bị trước giờ báo cáo (làm từ tối hôm trước)

### 2.1. Danh sách việc (tích từng ô, không bỏ ô nào)

| # | Việc | Làm thế nào | Vì sao |
|---|---|---|---|
| 1 | **Sao lưu `escrow.key`** ra 2 nơi (USB và mail) | File nằm cạnh file cấu hình (`code\host\escrow.key`; khóa `app.escrow.keyFile`). Có dạng `SBC-SCHOOL-KEY-V1 <64 ký tự hex>` | Mất file này thì thẻ cũ **không** cấp lại PIN được (B6). Máy mới tự sinh khóa mới, không khớp thẻ cũ |
| 2 | Dùng **CSDL riêng cho buổi demo**, rỗng | Trong `app.local.properties` đặt `db.url` có tên CSDL riêng, ví dụ `databaseName=the_sinh_vien_demo` (SQL Server) hoặc `jdbc:sqlite:the_sinh_vien_demo.db`. Có `db.autoCreate=true` nên phần mềm tự tạo | Số thẻ bắt đầu từ `…-000001`, bảng sạch, truy vấn B9 ra đúng 1–3 dòng. **Đừng** in mật khẩu `sa` ra màn hình hay đưa vào tài liệu |
| 3 | Chốt chế độ thẻ: `card.mode=jcardsim` | Là chế độ đã chạy thử đủ 10 bước. Chế độ `pcsc` (JCIDE) chỉ dùng nếu đã tập ít nhất 2 lần | Xem mục 8 |
| 4 | Chuẩn bị **2 sinh viên chưa có thẻ** cho B8 | Đăng nhập admin, màn "Cấp thẻ hàng loạt", nút "Thêm sinh viên…", điền form rồi "Thêm vào danh sách" (dữ liệu ở mục 7.1) | Để B8 chỉ phải bấm "Chọn chưa có thẻ". Gõ form trước mặt cô tốn 40 giây một người |
| 5 | Tạo 2 **file ảnh sai** để B2 | `anh-gia.jpg` (file chữ đổi đuôi `.jpg`) và `anh-be.png` (ảnh 30×30). Để trên Desktop | Cô bảo "ảnh giả thì sao" là chuyện chắc chắn |
| 6 | Mở sẵn **công cụ SQL**, 7 tab truy vấn (mục 7.2) | SSMS (SQL Server) hoặc công cụ SQLite bất kỳ, đã đăng nhập | Gõ SQL trước cô rất dễ sai dấu |
| 7 | Nhớ **PIN quản trị thẻ = `87654321`** | Nút "Điền dữ liệu mẫu" **không** điền ô này, phải gõ tay | Quên là phát hành không được |
| 8 | **Chụp ảnh dự phòng** từng bước | Có sẵn 14 ảnh giao diện trong `code\test\anh-giao-dien\` (do `run-test.cmd` chụp, 00–13). Chụp thêm ảnh thật của máy mình cho B3–B7 | Kế hoạch B cuối cùng khi máy treo |
| 9 | Chạy trước **`run-feature-test.cmd`** | Phải thấy 126 dòng đạt (SQLite). Nếu đỏ, đừng demo, tìm lỗi trước | Báo cáo với cô "đã có bộ test" mà test đỏ thì rất tệ |
| 10 | Tập **kiểm đồng hồ**: một người cầm điện thoại đọc mốc từng phút | Hình 1 | Dễ quá giờ nhất ở B4 và B6 vì đổi vai đăng nhập |
| 11 | **Đóng** mọi cửa sổ khác, tắt thông báo, phóng chữ cỡ lớn (`ui.fontSize` trong `app.properties`) | Cả phòng nhìn màn hình máy chiếu | Chữ nhỏ là cô không thấy bạn làm gì |
| 12 | Có **bản in** bảng "một trang cần thuộc" ([quiz-on-tap.md](quiz-on-tap.md), mục 4) và **mã SQL** | In giấy | Bị hỏi dồn thì liếc được |

### 2.2. Lệnh chạy phần mềm

```text
code\host\chay-phan-mem.cmd
```

Lệnh này **xóa** thư mục `code\host\build`, biên dịch lại rồi chạy `sinhvien.ui.App`; nếu có `app.local.properties` thì dùng nó, không thì dùng `app.properties`. Đừng chạy lệnh này **trong lúc đang báo cáo**: biên dịch mất thời gian. Mở phần mềm **trước** 5 phút và để nguyên ở màn đăng nhập.

### 2.3. Trạng thái cần có lúc bắt đầu

* CSDL demo rỗng (chỉ có 3 tài khoản mẫu và 3 phòng 515/769/1025; **không có sinh viên nào**, nên dữ liệu phải do "Điền dữ liệu mẫu" hoặc form "Thêm sinh viên…" tạo ra).
* Thẻ giả lập là **thẻ trắng** (mới mở phần mềm). Trong chế độ `jcardsim`, đóng phần mềm = thẻ trở lại trắng; còn nút "Rút thẻ" thì **giữ nguyên dữ liệu** thẻ.
* Khung "Nhật ký APDU" **bật sẵn** (nút "Ẩn/hiện nhật ký APDU" ở thanh trên).

### 2.4. Tài khoản và mã dùng trong buổi demo

| Dùng cho | Tên đăng nhập / mã | Mật khẩu / PIN |
|---|---|---|
| Quản trị | `admin` | `admin@123` |
| Thu ngân | `thungan` | `thungan@123` |
| Giảng viên | `gv` | `gv@123` |
| PIN quản trị **của thẻ** | (không có tên) | `87654321` (PUK quản trị `876543210987`, **chưa dùng** trong demo) |
| PIN mặc định của sinh viên | | `111111` (khóa `app.pin.default`) |
| PUK sinh viên (tự gõ) | | `55667788` |
| PIN đổi lần đầu (B4) | | `246813` |
| PIN mới sau khi mở khóa bằng PUK (B5) | | `597314` |
| PIN đổi lần đầu sau khi admin cấp lại (B6) | | `731905` |

Các PIN `246813`, `597314`, `731905` đều đã chạy qua `PinPolicy.problem` và được chấp nhận (không phải dãy liên tiếp, không phải ngày sinh `09/10/2002`, không trùng PIN mặc định).

## 3. Chia vai cho nhóm

Báo cáo chỉ một người cầm máy, nhưng **cả nhóm đều phải đứng trả lời**. Gợi ý chia (tùy số người, cô có thể gọi bất kỳ ai):

| Vai | Làm gì | Không được làm |
|---|---|---|
| **Người cầm máy** (Thu) | Bấm chuột, gõ, theo kịch bản. Chỉ nói **một câu ngắn** mỗi bước | Giải thích dài trong lúc đang bấm |
| **Người dẫn** | Nói thành lời lý do mỗi bước (câu gợi ý ở dưới), theo mốc giờ | Cướp chuột |
| **Người giữ giờ + SQL** | Đọc mốc phút, mở tab SQL đúng lúc B7 và B9, chạy câu "trả lại nguyên trạng" sau B7 | Nói chen khi người dẫn đang nói |
| **Người dự phòng** | Cầm ảnh chụp dự phòng, bản in, thẻ giả lập thứ hai (phần mềm chạy ở máy thứ hai) | |

Nhóm 2 người thì: người dẫn kiêm giữ giờ. Nhóm 1 người (đi một mình): bỏ bớt B8 và B10 (mục 6.3).

## 4. Mười bước chi tiết

> Cách đọc mỗi bước: **Thao tác** (làm theo số thứ tự) → **Sẽ thấy** (kết quả đúng) → **Nói** (câu gợi ý) → **Cô có thể ngắt** (và trả lời nhanh) → **Kế hoạch B**.

![Hình 3. Mười bước demo và kế hoạch B](hinh/h03-10-buoc-demo-ke-hoach-b.svg)

### B0. Mở đầu và cắm thẻ trắng (0:00 – 0:45)

**Thao tác**
1. Ở màn đăng nhập gõ `admin` / `admin@123`, bấm đăng nhập.
2. Bấm nút **"Kết nối thẻ"** ở thanh trên (trong chế độ jcardsim thẻ là thẻ trắng mới).

**Sẽ thấy:** chip trạng thái ở thanh trên ghi **"Thẻ trắng – chưa phát hành"**; nút đổi thành **"Rút thẻ"**.

**Nói:** "Em xin giới thiệu: đây là hệ thống thẻ sinh viên Smart Card. Thẻ là một applet Java Card chạy trên thẻ, phần mềm quản lý bằng Java Swing, dữ liệu lưu SQL Server. Bây giờ em sẽ đi qua một vòng đời của thẻ, từ phát hành tới khi thẻ bị khóa rồi được cứu."

**Cô có thể ngắt:** "Thẻ thật hay thẻ giả?" → "Hôm nay em chạy trên thẻ giả lập jCardSim cùng một mã applet, đã đóng gói CAP Java Card 2.2.2, 0 lỗi, 9324 byte. Phần chạy trên JCIDE là bước nhóm làm thử riêng." (nói **đúng sự thật** như mục 8).

**Kế hoạch B:** không kết nối được → xem mục 6.1.

### B1. Phân quyền: ai được làm gì (0:45 – 2:30), yêu cầu R1

**Thao tác**
1. Ở thanh bên của quản trị đếm cùng cô: **11 màn hình** (Tổng quan, Phát hành thẻ, Cấp thẻ hàng loạt, Sinh viên & thẻ, Thông tin thẻ, Mã PIN, Ví & lịch sử, Thu ngân, Điểm danh, Bảo mật thẻ, Thống kê).
2. Mở màn **"Bảo mật thẻ"**, kéo xuống bảng **"Phân quyền: ai được làm gì"** (ma trận vai trò × chức năng).
3. Chỉ vào các dòng: chỉ **quản trị** có "Phát hành thẻ", "Cấp thẻ hàng loạt", "Cấp lại PIN bằng escrow", "Khóa/mở thẻ", "Quản lý sinh viên". Thu ngân có nạp tiền và thanh toán. Giảng viên chỉ điểm danh. Sinh viên đổi PIN và đọc thẻ của mình.
4. (Sẽ cho thấy tận mắt ở B4 và B6) Nói: "ba vai trò còn lại sẽ thấy ít màn hình hơn: thu ngân 3 màn, giảng viên 2, sinh viên 4".

**Sẽ thấy:** bảng ma trận. Lưu ý: **quản trị bị cấm trên nền tảng điện thoại** (hàm `Permissions.allowed(role, function, platform)` trả sai cho `Platform.MOBILE`). Đây là chỗ đáp lời cô "admin phải ở web/desktop".

**Nói:** "Phần mềm có ba tài khoản cán bộ và một chế độ sinh viên dùng thẻ + PIN. Quyền được viết một nơi duy nhất là lớp `Permissions`, cả thanh bên lẫn nút bấm đều đọc từ đó. Quản trị chỉ chạy trên máy tính."

**Cô có thể ngắt**
* "Nếu ai đó gọi thẳng chức năng mà không qua giao diện?" → "Phân quyền ở **phần mềm** ngăn người dùng, còn với **thẻ** thì thẻ tự kiểm: mọi lệnh ghi và cấp lại PIN đều đòi PIN quản trị của thẻ (SW 6982 nếu chưa xác thực)." Xem [01-phan-quyen](../01-phan-quyen/README.md).
* "Vì sao admin không ở điện thoại?" → "Vì quản trị giữ PIN quản trị thẻ và khóa trường `escrow.key`, không để trên thiết bị dễ mất."

**Kế hoạch B:** màn "Bảo mật thẻ" chậm → mở ảnh `09-bao-mat-the.png` trong `code\test\anh-giao-dien\`.

### B2. Kiểm dữ liệu: nhập sai, bị chặn, báo đủ lỗi (2:30 – 4:15), yêu cầu R2

**Thao tác**
1. Màn **"Phát hành thẻ"**. Bấm **"Điền dữ liệu mẫu"** (nó chọn ngẫu nhiên 1 trong 3 sinh viên mẫu).
2. **Phá** dữ liệu cho cô thấy, gõ đè một lượt: Họ tên `Nguyen Van A 123`; Ngày sinh `31/02/2002`; Số điện thoại `12345`; Email `abc@`; Hạn thẻ `01/01/2020`; Số CCCD `123`.
3. Bấm **"Phát hành thẻ"** (chưa cần PIN quản trị, phần mềm kiểm dữ liệu **trước**).
4. Đọc to danh sách lỗi trong hộp thoại, đóng lại.
5. Bấm **"Chọn ảnh…"**, chọn `anh-gia.jpg`; đọc lỗi. Chọn tiếp `anh-be.png`; đọc lỗi.
6. Bấm lại **"Điền dữ liệu mẫu"** và bấm **"Tạo ảnh mẫu"** (nó sửa hết).

**Sẽ thấy:** hộp thoại mở đầu bằng "Dữ liệu chưa hợp lệ, sửa rồi phát hành lại:" rồi **sáu dòng cùng lúc** (đây là kết quả đã chạy):

```text
• Họ và tên: chỉ gồm chữ cái, khoảng trắng, dấu chấm, dấu nháy, gạch nối (không có chữ số hay ký hiệu lạ)
• Ngày sinh: phải là ngày có thật theo dạng dd/MM/yyyy (vd 09/10/2002)
• Hạn thẻ: thẻ đã hết hạn từ 01/01/2020
• Số điện thoại: không đúng số Việt Nam (di động 10 số bắt đầu 03/05/07/08/09, hoặc cố định 02x; ...)
• Email: không đúng dạng ten@ten-mien.xx (tối đa 100 ký tự)
• Số CCCD: phải đúng 12 chữ số
```

Ảnh giả: "Không phải ảnh JPEG hoặc PNG (kiểm tra theo nội dung file, không theo đuôi tên)". Ảnh bé: "Ảnh 30×30 quá nhỏ, tối thiểu 60×80".

**Nói:** "Điểm em muốn cô thấy là phần mềm **không bắt sửa từng lỗi một**. Nó gom hết rồi báo một lần. Ngày 31/02 bị bắt vì kiểm ngày theo kiểu **STRICT** dd/MM/yyyy. Ảnh thì kiểm theo **nội dung file** (byte đầu FF D8 hoặc chữ ký PNG), không tin đuôi tên."

**Cô có thể ngắt**
* "CCCD 12 số thì sao nữa?" → "Ba số đầu là mã tỉnh 001–096; số thứ 4 cho giới tính và thế kỷ; hai số sau là năm sinh. Nếu CCCD ghi `001202123456` mà giới tính Nữ thì báo 'số thứ 4 cho biết giới tính Nam, không khớp'. Nếu `001303123456` mà ngày sinh năm 2002 thì báo 'số thứ 4–6 cho biết sinh năm 2003'." (Hai ví dụ này đã chạy thật.)
* "Số điện thoại +84 thì sao?" → "Chấp nhận `+84 382 329 310` và chuẩn hóa thành `0382329310` rồi ghi lại vào ô."
* "Vì sao còn kiểm ở phía thẻ?" → "Thẻ chỉ kiểm độ dài và dung lượng (F-12). Luật nghiệp vụ nằm ở phần mềm. Thẻ là lớp cuối chặn dữ liệu quá cỡ."

**Kế hoạch B:** gõ sai lúc đang phá dữ liệu → bấm "Điền dữ liệu mẫu" làm lại, đừng cố sửa từng ô. Xem thư mục [06-validate-anh](../06-validate-anh/README.md).

### B3. Phát hành thẻ với PIN mặc định (4:15 – 6:00), yêu cầu R3, R4, R5, R7

**Thao tác**
1. (Dữ liệu đã sạch từ B2.) Nhìn ô **"Số thẻ kế tiếp"**: dạng `KMA-yyyyMMdd-000001`.
2. Ô **"Cách cấp PIN ban đầu"**: giữ **"Mặc định – bắt đổi PIN lần đầu"**.
3. Ô PUK: **xóa số ngẫu nhiên và gõ `55667788`** (để B5 còn nhớ). Ô PIN quản trị thẻ: gõ `87654321`.
4. Bấm **"Phát hành thẻ"**; cho cô nhìn 7 bước tiến trình chạy.
5. Hộp thoại **"Phát hành thành công"**: đọc số thẻ, PIN ban đầu, PUK, dòng "Khóa khôi phục (escrow): có …", modulus RSA.

**Sẽ thấy:** `Đã phát hành thẻ KMA-<ngày>-000001 (<mã SV>) cho <họ tên>.` / `PIN ban đầu: 111111  (đưa sinh viên; thẻ BẮT ĐỔI ở lần dùng đầu)` / `PUK: 55667788 …` / `Khóa khôi phục (escrow): có – quản trị cấp lại PIN được khi quên cả PIN lẫn PUK`. Chip: "<mã SV> · Thẻ thật · Chưa đổi PIN lần đầu".

**Nói:** "Quản trị phát hành thẻ **mà không cần sinh viên đứng đó**: thẻ nhận PIN mặc định, cờ 'phải đổi PIN' bật. Số thẻ có quy tắc đơn vị – ngày cấp – số thứ tự và là duy nhất trong CSDL. Ảnh được mã hóa AES-128 ngay **trên thẻ** bằng khóa DEK ngẫu nhiên sinh trên thẻ."

**Cô có thể ngắt**
* "Khi khởi tạo thì cái gì giữ lại, cái gì gửi đi?" (câu cô đã hỏi trên lớp) → "Thẻ giữ khóa riêng RSA (không bao giờ ra khỏi thẻ), DEK, và **không** giữ khóa khôi phục RK, chỉ giữ bản bọc `dekByEsc` và giá trị kiểm. Máy tính ghi vào CSDL: khóa **công khai** RSA, số thẻ, nonce escrow, vân tay khóa, số vòng KDF. Salt của PBKDF2 thì sinh và giữ **trên thẻ**. Xem [05-phat-hanh-xac-thuc](../05-phat-hanh-xac-thuc/README.md)."
* "Vì sao KMA?" → "Là mã đơn vị, cấu hình `app.card.unit`." Số thẻ: `KMA-20270104-…` nếu báo cáo ngày 04/01/2027.
* "PIN mặc định giống nhau thì nguy hiểm?" → "Nên mới **bắt đổi** ở lần dùng đầu và cấm đặt lại đúng PIN mặc định, và thẻ **từ chối mọi thao tác** cho tới khi đổi (B4). Nếu muốn khác, đổi `app.pin.initial` sang `random` hoặc `own`."

**Kế hoạch B:** lỗi "PIN quản trị" → bạn gõ sai 5 lần thì thẻ khóa PIN quản trị; mở thẻ trắng mới (đóng và mở lại phần mềm). Phát hành thất bại giữa chừng thì thẻ chưa ACTIVE (trạng thái ghi **sau cùng**), xem [05](../05-phat-hanh-xac-thuc/README.md).

### B4. Dùng thẻ trước khi đổi PIN: bị chặn 6986 (6:00 – 8:15), yêu cầu R3

**Thao tác**
1. Bấm biểu tượng đăng xuất ở cuối thanh bên (phần mềm tự rút thẻ). Đăng nhập `thungan` / `thungan@123`. Bấm **"Kết nối thẻ"**.
2. Cho cô thấy thanh bên chỉ còn **3 màn**: Thu ngân, Ví & lịch sử, Bảo mật thẻ.
3. Màn **"Thu ngân"**: nhập Số tiền `50`, ô "Sinh viên nhập PIN" gõ `111111`, bấm **"Nạp tiền"**.
4. Đọc lỗi; chỉ vào **dòng `<< 69 86`** trong khung Nhật ký APDU.
5. Đăng xuất. Ở màn đăng nhập bấm **"Sinh viên – dùng thẻ và mã PIN"**. Bấm **"Kết nối thẻ"**. Có **4 màn**.
6. Vào **"Thông tin thẻ"**, bấm **"Đọc thẻ (nhập PIN)"**. Hộp thoại **"Nhập mã PIN"**: gõ `111111`.
7. Hộp thoại **"Đổi PIN lần đầu"** hiện ra: nhập PIN mới `246813` hai lần. (Thử trước: gõ lại `111111` để cho cô thấy bị từ chối: "PIN mới phải khác PIN hiện tại".)
8. Hộp thoại **"Đã kích hoạt thẻ"**. Thông tin sinh viên và ảnh hiện ra. Vào **"Ví & lịch sử"**, chip đã là "Thẻ thật · Đã nhập PIN".

**Sẽ thấy:** ở bước 4 lỗi: *Thẻ chưa kích hoạt: sinh viên phải đổi PIN ban đầu trước khi dùng (màn "Mã PIN")*. Ở bước 7 các lỗi PIN yếu: `123456` → "PIN không được là dãy liên tiếp (vd 123456, 654321)"; `091002` (ngày sinh 09/10/2002) → "PIN không nên trùng ngày / năm sinh của chính bạn".

**Nói:** "Thẻ vừa phát hành có cờ `pinMustChange`. Quầy thu ngân thậm chí **chưa nhập PIN** đúng thì thẻ đã từ chối với mã 6986, vì cổng này kiểm trước PIN. Sau khi sinh viên đổi PIN lần đầu, cờ tắt, và mọi chức năng mở."

**Cô có thể ngắt**
* "Đổi PIN thì dữ liệu có phải mã lại?" → "Không. Dữ liệu mã bằng DEK. Đổi PIN chỉ **bọc lại DEK** dưới khóa dẫn xuất từ PIN mới (một khối 16 byte), nên đổi PIN nhanh và dữ liệu cũ đọc được ngay."
* "Nếu đặt PIN mới trùng PIN cũ?" → "Thẻ trả `6A80` (SW_WRONG_DATA) khi còn cờ phải đổi, nên không lách được bằng cách gõ lại PIN ban đầu."
* "6986 là gì?" → "`0x6986` là mã tự đặt của nhóm: *PIN must change first*, thuộc nhóm 69xx (command not allowed)."

**Kế hoạch B:** đăng nhập sai vai → đăng xuất, đăng nhập lại (7 giây). Nếu hết giờ: bỏ bước 1–4 (thu ngân), chỉ làm từ bước 5, rồi nói bằng lời "thu ngân sẽ nhận 6986" và chỉ vào dòng log ở ảnh dự phòng. Xem [04-pin-vong-doi](../04-pin-vong-doi/README.md).

### B5. Sai PIN 3 lần là khóa; mở bằng PUK (8:15 – 10:00), yêu cầu R9

**Thao tác**
1. Vẫn là chế độ sinh viên. Bấm **"Rút thẻ"** rồi **"Kết nối thẻ"** (phiên PIN trên thẻ bị xóa, nên phần mềm sẽ hỏi lại PIN).
2. **"Thông tin thẻ"** → **"Đọc thẻ (nhập PIN)"** → gõ `000000`. Lần 1: lỗi "Sai mã, còn 2 lần thử". Bấm lại, gõ `000000` lần 2: "còn 1 lần". Lần 3: "Mã đã bị khóa do nhập sai quá số lần".
3. Hộp thoại tự bật **"MÃ PIN BỊ KHÓA"**; chip: "<mã SV> · PIN bị khóa".
4. Thử PIN **đúng** `246813`: vẫn bị từ chối (khóa rồi thì đúng cũng không vào).
5. Vào **"Mã PIN"**, thẻ **"Quên PIN – mở khóa bằng PUK"**: gõ PUK `55667788`, PIN mới `597314` hai lần, bấm **"Mở khóa và đặt PIN mới"**.
6. Hộp thoại **"Đã mở khóa"**: "PIN mới đã được đặt, bộ đếm sai về 3. Dữ liệu trên thẻ còn nguyên."

**Sẽ thấy trong nhật ký APDU:** `<< 63 C2`, `<< 63 C1`, `<< 69 83`, rồi dòng `>> B0 23 00 00 .. ** (đã che .. byte có PIN)` và `<< 90 00`. Nếu thử PUK sai: `63 C4` (còn 4 lần trong tổng 5).

**Nói:** "Sai 3 lần là bộ đếm `OwnerPIN` về 0 và thẻ trả 6983. Không còn cách thử tiếp bằng PIN. Mã PUK có 5 lần thử riêng; đúng PUK thì bộ đếm PIN về lại 3 và **dữ liệu không mất**, vì PUK cũng giữ một bản bọc DEK riêng (`dekByPuk`)."

**Cô có thể ngắt**
* "Sao không xóa dữ liệu khi khóa?" → "Khóa ≠ xóa. Dữ liệu vẫn mã hóa, chỉ không ai mở được tới khi có PUK hoặc admin cấp lại."
* "Hết 5 lần PUK thì sao?" → "Thẻ chuyển sang trạng thái LOCKED: mọi lệnh trả `6400`, chỉ còn bốn lệnh của quản trị chạy được (GET_STATUS, VERIFY_ADMIN, UNBLOCK_ADMIN, SET_LOCK). Admin bấm 'Mở khóa thẻ đang cắm' (màn Sinh viên & thẻ, cần PIN quản trị thẻ) rồi dùng **escrow** để cấp lại PIN (B6). Hai bước, vì lệnh cấp lại PIN chỉ chạy khi thẻ đang ACTIVE."
* "Kẻ cắp chép EEPROM dò PIN offline?" → "Đây là điểm yếu **F-11** em đã đo: mỗi lần thử PBKDF2 ~0,27–0,32 ms trên máy tính, PIN 6 số 10⁶ khả năng ≈ 270–320 giây cho một luồng. Hướng khắc phục: PIN dài hơn, tăng số vòng, hoặc dùng bộ nhớ an toàn của thẻ thật." (Nói rõ đây là hạn chế đã biết.)

**Kế hoạch B:** quên PUK → PUK ở ngay hộp thoại B3 (đã ghi). Nếu thật sự quên: tiếp tục sang B6, dùng chính đây làm ví dụ "quên cả PUK" (rất hợp!).

### B6. Quên cả PUK: admin cấp lại PIN bằng escrow (10:00 – 11:45), yêu cầu R5

**Thao tác**
1. Đăng xuất, đăng nhập `admin`, **"Kết nối thẻ"**.
2. Vào **"Mã PIN"**, thẻ **"Quản trị: cấp lại PIN (escrow)"**, bấm **"Cấp lại PIN bằng khóa khôi phục"**.
3. Hộp thoại xác nhận **"Cấp lại PIN"**: đồng ý. Hộp **"PIN quản trị thẻ"**: gõ `87654321`.
4. Hộp thoại **"Đã cấp lại PIN"** hiện PIN tạm (với `app.pin.initial=default` là `111111`).
5. Vào **"Thông tin thẻ"** → **"Đọc thẻ (nhập PIN)"**: gõ PIN tạm → hộp **"Đổi PIN lần đầu"**: đặt `731905` (đóng vai sinh viên).
6. Thông tin thẻ hiện ra: **họ tên và ảnh giống hệt** trước đó. Thẻ **"Thông tin chỉ lưu trong CSDL"** (chỉ quản trị thấy) hiện CCCD và thường trú.

**Sẽ thấy:** `Đã cấp lại PIN: PIN tạm của thẻ KMA-…-000001: 111111 … Dữ liệu trên thẻ vẫn đọc được.`

**Nói:** "Sinh viên quên PIN và làm mất tờ PUK. Quản trị không cần PUK: phần mềm **tính lại** khóa khôi phục RK từ khóa trường `escrow.key` cộng số thẻ và nonce. RK không lưu ở đâu cả. Thẻ kiểm RK **trước** khi mở DEK, đúng thì bọc lại DEK dưới PIN tạm. DEK giữ nguyên nên ảnh và thông tin cũ còn nguyên."

**Cô có thể ngắt**
* "Vậy admin đọc được dữ liệu của sinh viên?" → "Admin có khóa trường nên về lý thuyết có thể khôi phục. Đó là **đánh đổi có chủ đích** của escrow: quản trị thu hồi được dữ liệu khi sinh viên mất cả hai mã. Giảm rủi ro bằng cách cất `escrow.key` ngoại tuyến, và ghi nhật ký người cấp lại."
* "Nếu gửi RK sai?" → "Thẻ trả `6984` và **không** làm hỏng gì: nó kiểm `H('E'‖RK)` trước khi giải mã, nếu không giải ra DEK rác sẽ ghi đè làm mất dữ liệu vĩnh viễn." (Test: `FeatureTest` mục escrow, "Khóa khôi phục SAI 1 bit -> 6984".)
* "Sao không khóa PIN lần nữa rồi mới cấp lại?" → "Test đã chứng minh trường hợp PIN còn 0 lượt: sau escrow còn 3 lượt (`FeatureTest`: 'PIN hết khóa (3 lượt)'). Trên sân khấu em bỏ bước khóa lần hai cho đủ giờ."
* "Thẻ phát hành không có escrow thì sao?" → "Báo 'phát hành KHÔNG kèm khóa khôi phục – không cấp lại PIN được (còn cách PUK)'. Thẻ trả 6985."

**Kế hoạch B:** máy báo "chưa có khóa trường (`escrow.key`)" → bạn đã mở nhầm thư mục. Khôi phục file `escrow.key` đã sao lưu (mục 2.1, dòng 1) đặt cạnh file cấu hình rồi mở lại phần mềm. Nếu CSDL không có bản ghi thẻ khớp, phần mềm báo "CSDL không có bản ghi thẻ … khớp với thẻ đang cắm": bạn đã đổi CSDL sau khi phát hành.

### B7. Xác thực RSA và thẻ giả (11:45 – 13:15), yêu cầu R8

**Thao tác**
1. Vào **"Bảo mật thẻ"**. Bấm **"Đọc khóa công khai"**: chip **"Trùng với khóa lưu trong CSDL"**.
2. Bấm **"Xác thực thẻ (challenge–response)"**: chip **"Chữ ký hợp lệ → THẺ THẬT"**. Chỉ vào thẻ "Thẻ đang cắm" (số thẻ, KDF, escrow, vân tay khóa).
3. **Giả mạo:** người giữ giờ chạy câu SQL (mục 7.3) đổi số mũ công khai trong CSDL:
   ```sql
   UPDATE the SET rsa_exponent = '03' WHERE ma_sv = '<mã SV của bạn>' AND trang_thai = 'ACTIVE';
   ```
4. Bấm **"Đọc lại thẻ"** ở thanh trên. Chip chuyển thành "<mã SV> · Không xác thực được"; hộp thoại **"THẺ KHÔNG HỢP LỆ"**.
5. Bấm **"Xác thực thẻ (challenge–response)"** lần nữa: chip đỏ **"Chữ ký sai → THẺ GIẢ"**.
6. **Trả nguyên trạng ngay:**
   ```sql
   UPDATE the SET rsa_exponent = '010001' WHERE ma_sv = '<mã SV của bạn>' AND trang_thai = 'ACTIVE';
   ```
   rồi **"Đọc lại thẻ"** (chip trở lại "Thẻ thật").

**Nói:** "Phần mềm gửi một **challenge** ngẫu nhiên 16 byte. Thẻ ký `0x41 ‖ độ dài số thẻ ‖ mã thẻ ‖ challenge` bằng khóa riêng RSA-1024 SHA1withRSA. Máy tính kiểm chữ ký bằng khóa công khai **lấy từ CSDL**, không phải từ thẻ, vì thẻ giả cũng tự trả được khóa của nó. Để cho cô thấy thẻ giả, em sửa khóa công khai trong CSDL; chữ ký thật của thẻ sẽ không khớp, và phần mềm nói THẺ GIẢ."

**Cô có thể ngắt**
* "Vì sao ký cả mã thẻ?" → "Để chữ ký gắn với **danh tính** thẻ, kẻ gian không đem chữ ký của thẻ A trình cho thẻ B được. Challenge ngẫu nhiên mới mỗi lần nên chống **phát lại**."
* "Sao chọn RSA-1024?" → "Giới hạn của Java Card 2.2.2/jCardSim mà nhóm dùng; ghi rõ là hạn chế (xem phần 'nếu làm tiếp'). RSA-2048 là hướng nâng cấp nếu thẻ hỗ trợ."
* "Thẻ giả thật sự (chép giao thức) làm được gì?" → "Không có khóa riêng của thẻ thật thì không ký đúng được. Muốn giả phải chiếm khóa riêng, mà khóa riêng sinh **trên thẻ** và không có lệnh nào đọc ra."

**Kế hoạch B:** không có công cụ SQL → mở ảnh dự phòng hoặc nói bằng lời và chỉ test `BatchLockTest`: "CSDL có thẻ của mã này nhưng khóa không khớp -> NOT_GENUINE". Một cách giả khác không cần SQL: dùng **thẻ trắng khác** (B8) rồi nhấn "Xác thực thẻ": phần mềm báo "THẺ CHƯA ĐĂNG KÝ" vì thẻ lạ không có trong CSDL. Xem [05-phat-hanh-xac-thuc](../05-phat-hanh-xac-thuc/README.md).

### B8. Cấp nhiều thẻ liên tiếp (13:15 – 14:45), "demo nhiều thẻ"

**Thao tác**
1. Màn **"Cấp thẻ hàng loạt"**. Bấm **"Chọn chưa có thẻ"** (hai sinh viên thêm sẵn). Cho cô thấy nút **"Thêm sinh viên…"** (không cần mở).
2. Bấm **"Bắt đầu cấp (2 sinh viên)"**. Hộp thoại **"Giao PIN/PUK"**: để **"Hiện PIN/PUK trên màn hình sau mỗi thẻ (không tạo file)"**, bấm **"Tiếp tục"**.
3. Hộp thoại **"PIN quản trị thẻ"**: `87654321`.
4. Bấm **"Cấp thẻ cho <mã SV>"**. Vì thẻ đang cắm (thẻ của B3) **không trắng**, hộp thoại **"Thẻ giả lập không trắng"** hỏi "Thay bằng thẻ trắng mới?": bấm đồng ý.
5. Xem PIN/PUK hiện ra cho thẻ 1, bấm **"Đã rút thẻ – tiếp tục"** (jCardSim tự thay thẻ trắng khác), rồi **"Cấp thẻ cho <mã SV>"** của người 2.
6. Cuối: hàng đợi báo đã xong; nói nhanh có nút **"Xuất kết quả đợt cấp (CSV)"** và phiếu bàn giao.

**Sẽ thấy:** hai số thẻ liên tiếp (ví dụ `KMA-20261218-000002` và `…-000003`). Thẻ của B3 **mất** (thẻ giả lập bị thay), nên **đừng** quay lại thao tác trên thẻ đó sau B8.

**Nói:** "Nhiều thẻ: mỗi thẻ có số thẻ riêng, PUK ngẫu nhiên riêng, cùng PIN mặc định và bắt đổi PIN lần đầu. Hàng đợi cho phép tạm dừng, bỏ qua một người, làm lại mục lỗi. Nếu có sự cố giữa chừng, thẻ chưa ACTIVE nên không bao giờ có thẻ dở dang đã dùng được."

**Cô có thể ngắt**
* "Hai thẻ có khóa RSA khác nhau không?" → "Có, mỗi thẻ sinh cặp khóa riêng trên thẻ khi khởi tạo; modulus khác nhau." (Chỉ nói thế nếu bạn đã xem ở màn "Bảo mật thẻ" hoặc cột `rsa_modulus`.)
* "Sinh viên chưa có mặt thì ai đặt PIN?" → "Chính vì thế có PIN mặc định và bắt đổi lần đầu (yêu cầu R3). Chế độ 'Sinh viên tự đặt tại quầy' chỉ dùng cho cấp **từng thẻ**, cấp hàng loạt được coi như ngẫu nhiên."

**Kế hoạch B:** chạy chậm → chỉ cấp **1** thẻ rồi chuyển sang B9. Trên JCIDE mỗi thẻ trắng tiếp theo là **Stop rồi Run** (Shift+F5, Ctrl+F8, mất 20–30 giây), không làm tự động được; vì vậy trên JCIDE chỉ demo **2** thẻ và để cô thấy thời gian đó. Xem [05](../05-phat-hanh-xac-thuc/README.md), mục cấp hàng loạt.

### B9. Mở CSDL (14:45 – 16:00), yêu cầu R4, R5

**Thao tác:** chạy lần lượt các truy vấn Q1, Q2, Q3 (mục 7.2) trong công cụ SQL (hai biến thể ở Q3 cho SQLite và SQL Server).

**Sẽ thấy**
* **Q1** (`sinh_vien`): có cột `so_cccd` và `dia_chi_thuong_tru`, **hai trường chỉ có trong CSDL**, không có trên thẻ.
* **Q2** (`the`): `so_the` dạng `KMA-yyyyMMdd-NNNNNN`, `che_do_pin` (DEFAULT / RANDOM), `kdf_iter` = 1000, `nguoi_phat_hanh` = `admin`, `ngay_kich_hoat` (trống cho thẻ chưa đổi PIN), `van_tay_khoa` (vân tay khóa công khai), `escrow_nonce` (16 ký tự hex).
* **Q3** (`anh`): ảnh bắt đầu bằng 4 byte `53 42 43 31` = chữ `SBC1` (hex `53424331`). Kích thước lớn hơn JPEG gốc đúng 32 byte: 4 (nhãn `SBC1`) + 12 (IV) + 16 (thẻ xác thực GCM).

**Nói:** "Giống thẻ căn cước gắn chip: thẻ chứa thông tin chung, CSDL giữ thêm thông tin khác như CCCD và thường trú. Ảnh trong CSDL cũng **mã hóa AES-GCM** bằng khóa suy ra từ khóa trường, nên ai chép file CSDL cũng không xem được ảnh nếu không có `escrow.key`."

**Cô có thể ngắt**
* "Sao ảnh vừa ở thẻ vừa ở CSDL?" → "Thẻ giữ bản nhỏ (JPEG ≤ 7600 byte, 120×160) mã hóa bằng DEK của thẻ; CSDL giữ bản dùng cho phát hành lại và quản trị, mã hóa bằng khóa trường. Hai bản dùng hai khóa khác nhau, và dữ liệu CSDL liên kết với mã SV qua AAD của GCM."
* "Ảnh cũ chưa mã hóa?" → "Vẫn đọc được (phần mềm nhận ra nhãn `SBC1`; không có nhãn thì coi là ảnh cũ chưa mã hóa)."
* "Mật khẩu tài khoản ở đâu?" → Q5: cột `mat_khau_bam` là SHA-256(muối + mật khẩu), không lưu mật khẩu rõ.

**Kế hoạch B:** không mở được công cụ SQL → mở "Sinh viên & thẻ" (danh sách thẻ, số thẻ, trạng thái) và nói bằng lời; câu SQL đã chạy thật được in ở mục 7.2.

### B10. Nhật ký APDU: PIN bị che (16:00 – 16:45)

**Thao tác:** quay lại khung **"Nhật ký APDU"** (đã bật từ B0), cuộn lên các dòng đã sinh ra từ B4–B6, chỉ vào:

```text
>> B0 21 00 00 06 ** (đã che 6 byte có PIN)
<< 69 86
<< 63 C2
<< 63 C1
<< 69 83
```

**Nói:** "Nhật ký ghi y như Debug Shell của JCIDE. Các lệnh mang bí mật (INS 20, 21, 22, 23, 24, 25, 30, 51, 52) chỉ in phần đầu rồi che dữ liệu. Nên cả quay video lẫn chiếu máy chiếu cũng không lộ PIN."

**Cô có thể ngắt:** "Dữ liệu trả về thì sao?" → "Phần **trả về** chỉ cắt còn 12 byte đầu nếu dài trên 24 byte. Thông tin sinh viên đọc ra thẻ vẫn là bản rõ trong RAM máy tính, vì mục tiêu của thẻ là bảo vệ dữ liệu **lúc lưu trên thẻ**, không phải lúc đang hiển thị." (Nêu như một giới hạn.)

### B11. Kết (16:45 – 17:15)

**Nói** (thuộc lòng, 30 giây): "Tóm lại, nhóm làm đủ các yêu cầu cô nêu: phân quyền, kiểm dữ liệu, PIN mặc định bắt đổi, khóa 3 lần, KDF PBKDF2 có salt, DEK/KEK/escrow, số thẻ có quy tắc, xác thực RSA và demo nhiều thẻ. Nhóm cũng đã chạy bộ test với hàng trăm kiểm tra trên cả SQLite lẫn SQL Server, và biết rõ các hạn chế như F-11 (dò PIN offline từ EEPROM), F-12 (thẻ cho phép PIN yếu), F-13 (AES-CBC chưa có MAC). Nếu làm tiếp, nhóm sẽ thử trên thẻ thật, thêm MAC cho dữ liệu, và nâng RSA lên 2048. Em xin cảm ơn cô."

## 5. Bảng "Bẫy khi demo / khi bị hỏi"

| Bẫy | Hậu quả | Cách tránh |
|---|---|---|
| Gõ PIN quản trị sai 5 lần | Thẻ khóa PIN quản trị, phát hành không được nữa | Gõ chậm, đọc ô `87654321`. Trong jcardsim đóng phần mềm = thẻ trắng lại |
| Sau "Đổi PIN lần đầu" mà cô muốn xem **sai PIN** | Phần mềm không hỏi PIN vì phiên PIN vẫn còn | Bấm **"Rút thẻ" rồi "Kết nối thẻ"** (xóa phiên) trước khi gõ sai |
| Quay lại thao tác trên thẻ B3 sau B8 | Thẻ giả lập đã bị thay bằng thẻ trắng mới | Xong B7 là xong thẻ đầu |
| Quên bản sao `escrow.key` hoặc mở nhầm thư mục khi máy nhà | "Chưa có khóa trường" | Mục 2.1 dòng 1; dùng đúng `code\host\` |
| Mở phần mềm bằng `chay-phan-mem.cmd` lúc đang báo cáo | Biên dịch mất 20–60 giây, thư mục `build` bị xóa | Mở sớm 5 phút |
| Nút "Điền dữ liệu mẫu" chọn **ngẫu nhiên** sinh viên | Họ tên trên màn hình khác bản nháp của bạn | Đừng đọc trước họ tên, chỉ nói "sinh viên mẫu" |
| `ngay_kich_hoat` trống ở Q2 sau B6 | Cô hỏi "sao trống" | Đúng: sau escrow thẻ bị đặt lại "chưa kích hoạt" và `ngay_kich_hoat` trở về trống tới khi đổi PIN |
| Chuyển **nhiều vai** liên tục | Mất 15–20 giây mỗi lần, vượt giờ | Làm theo thứ tự B4 → B6 đã xếp; tránh đăng xuất thêm |
| Dùng `pcsc` khi chưa tập | Thẻ ảo không nhận | Mục 6.1 và mục 8 |

## 6. Kế hoạch B chi tiết

### 6.1. JCIDE (thẻ ảo) không thấy thẻ

Chỉ áp dụng nếu bạn chọn `card.mode=pcsc`.

| Triệu chứng | Nguyên nhân hay gặp | Cách xử |
|---|---|---|
| Phần mềm báo không thấy đầu đọc `JAVACOS Virtual` | Chưa Run thẻ ảo trong JCIDE, hoặc **"Enable PCSC Interface"** chưa bật (JCIDE mỗi lần mở lại là tắt) | JCIDE → Tool → IDE Options → bật "Enable PCSC Interface", rồi Ctrl+F8 (Debug → Run), đợi dòng "You can send apdu with PC/SC interface now" |
| Vẫn không thấy sau khi bật | Dịch vụ Smart Card tắt | `Get-Service SCardSvr` phải là Running |
| Vẫn không được trong 60 giây | | **Đổi sang `card.mode=jcardsim`**: sửa `app.local.properties`, chạy lại phần mềm (20 giây), tiếp tục từ B0 |
| Thẻ ảo "không trắng" lúc muốn cấp tiếp | Đã cấp một thẻ | JCIDE: Stop rồi Run (Shift+F5, Ctrl+F8). Tham số cài đặt: `38 37 36 35 34 33 32 31 00 38 37 36 35 34 33 32 31 30 39 38 37 [00 31 30 30 30]` (PIN quản trị `87654321`, PUK quản trị `876543210987`, tùy chọn số vòng KDF `1000` dạng ASCII). Không có tham số thì cài đặt **bị từ chối** (không có PIN quản trị mặc định) |

Hướng dẫn cài chi tiết: [../../07-cai-dat-chay-that.md](../../07-cai-dat-chay-that.md).

### 6.2. CSDL lỗi

| Triệu chứng | Cách xử |
|---|---|
| Báo lỗi kết nối SQL Server lúc mở phần mềm | Đổi `db.url` sang SQLite: `jdbc:sqlite:the_sinh_vien_demo.db`, chạy lại. SQLite có **cùng lược đồ** nên các bước giống hệt (đã chạy thử cả hai) |
| Báo "Lỗi CSDL" ở "Cấp lại PIN" | Bạn đổi CSDL sau khi phát hành thẻ này: thẻ không có bản ghi tương ứng. Phát hành lại một thẻ mới |
| Truy vấn `CONCAT` / `TOP` / `LIMIT` báo lỗi | Đừng dùng: SQLite và SQL Server khác cú pháp. Bộ Q1–Q7 ở mục 7.2 đã tránh |

### 6.3. Hết giờ thì cắt gì (theo thứ tự cắt đầu tiên)

1. **B10** (nhật ký APDU): đã nhìn thấy dần trong B4–B5. Chỉ nói một câu.
2. **B8** cấp hàng loạt: cấp 1 thẻ thay vì 2, hoặc chỉ mở màn hình và nói.
3. **Phần thu ngân của B4**: bỏ, bắt đầu từ bước 5.
4. **Phần "hộp thoại ma trận" của B1**: chỉ 3 dòng.
5. **Không bao giờ cắt**: B2, B3, B5, B6, B7 (đây là những chỗ cô chấm nhiều nhất).

### 6.4. Mất điện / treo / mất dữ liệu

* Phần mềm treo: đóng (thẻ giả lập trắng lại), mở lại (20 giây), **chuyển ngay sang bước kế tiếp** dùng dữ liệu đã có trong CSDL: phát hành lại thẻ trắng ở B3 mất 1 phút.
* Máy hỏng hẳn: lấy máy thứ hai (người dự phòng), hoặc **trình bày bằng ảnh chụp dự phòng** và nói trước: "Em xin phép mô tả bằng ảnh chụp ở phiên chạy thử."

## 7. Phụ lục

### 7.1. Dữ liệu mẫu

| Mã SV | Họ tên | Ngày sinh | Giới tính | Lớp | Khóa | Hạn thẻ | CCCD |
|---|---|---|---|---|---|---|---|
| CT070254 | Vũ Thị Hoài Thu | 09/10/2002 | Nữ | CT7C | | 30/06/2027 | 001302123456 |
| CT070333 | Phạm Như Ngọc | 15/03/2004 | Nữ | CT7C | | 30/06/2027 | 001304123457 |
| CT070351 | Nguyễn Thị Phương Thảo | 21/08/2004 | Nữ | CT7D | | 30/06/2027 | 036304123458 |

Ba dòng trên là dữ liệu của nút "Điền dữ liệu mẫu" (chọn ngẫu nhiên một dòng). Hạn thẻ `30/06/2027` còn hợp lệ vào ngày báo cáo 04/01/2027. Hai sinh viên thêm sẵn cho B8 dùng mã **khác** ba mã trên (ví dụ `CT070401`, `CT070402`) để khỏi trùng. Số điện thoại mẫu dùng được: `0382329310`. Email theo dạng `ten@ten-mien.xx`.

### 7.2. Bộ truy vấn SQL (chạy được trên cả SQLite lẫn SQL Server)

Đã chạy thật trên SQLite và SQL Server 2022 Express, cùng kết quả (ngày 18/12/2026).

| Tên | Câu lệnh |
|---|---|
| **Q1** Sinh viên (CCCD chỉ ở CSDL) | `SELECT ma_sv, ho_ten, ngay_sinh, so_cccd, dia_chi_thuong_tru FROM sinh_vien ORDER BY ma_sv` |
| **Q2** Thẻ (số thẻ, chế độ PIN, kích hoạt, vân tay khóa) | `SELECT id, ma_sv, so_the, trang_thai, kdf_iter, che_do_pin, nguoi_phat_hanh, ngay_kich_hoat, van_tay_khoa, escrow_nonce FROM the ORDER BY id` |
| **Q3a** Ảnh đã mã hóa (**SQLite**) | `SELECT ma_sv, LENGTH(anh) AS so_byte, HEX(SUBSTR(anh, 1, 4)) AS dau_hex, CAST(SUBSTR(anh, 1, 4) AS TEXT) AS dau_chu FROM sinh_vien ORDER BY ma_sv` |
| **Q3b** Ảnh đã mã hóa (**SQL Server**) | `SELECT ma_sv, DATALENGTH(anh) AS so_byte, CONVERT(VARCHAR(8), CAST(SUBSTRING(anh, 1, 4) AS VARBINARY(4)), 2) AS dau_hex, CAST(SUBSTRING(anh, 1, 4) AS VARCHAR(4)) AS dau_chu FROM sinh_vien ORDER BY ma_sv` |
| **Q4** Số thẻ trùng (phải **không có dòng nào**) | `SELECT so_the, COUNT(*) AS so_lan FROM the GROUP BY so_the HAVING COUNT(*) > 1` |
| **Q5** Tài khoản (mật khẩu chỉ ở dạng băm) | `SELECT ten_dang_nhap, vai_tro, mat_khau_bam FROM nguoi_dung ORDER BY ten_dang_nhap` |
| **Q6** Thẻ phát hành chưa kích hoạt | `SELECT ma_sv, so_the, che_do_pin FROM the WHERE ngay_kich_hoat IS NULL AND trang_thai = 'ACTIVE'` |
| **Q7** Sổ giao dịch (nạp tiền, điểm danh) | `SELECT ma_sv, loai, gia_tri, so_du_sau, bo_dem, dich_vu FROM giao_dich ORDER BY id` |

Kết quả mẫu của Q3 (cả hai hệ): `dau_hex = 53424331`, `dau_chu = SBC1`. Bản chạy thử có ảnh JPEG khoảng 1700 byte ra `so_byte = 1735` ở SQL Server.

**Chú ý cú pháp:** tránh `CONCAT`, `||`, `TOP`, `LIMIT` trong câu dùng chung. SQLite 3.41 chưa có `CONCAT`.

### 7.3. Hai câu "giả mạo" và "trả lại"

```sql
-- giả: đổi số mũ công khai của thẻ ACTIVE của một mã SV (THAY MÃ SV CỦA BẠN)
UPDATE the SET rsa_exponent = '03'     WHERE ma_sv = 'CT070254' AND trang_thai = 'ACTIVE';
-- trả lại ngay sau khi demo:
UPDATE the SET rsa_exponent = '010001' WHERE ma_sv = 'CT070254' AND trang_thai = 'ACTIVE';
```

Đã chạy thật: sau câu thứ nhất, nút "Xác thực thẻ" cho "THẺ GIẢ"; sau câu thứ hai trở lại "THẺ THẬT". Đây chỉ là cách **mô phỏng** thẻ giả (CSDL mang khóa khác khóa thật của thẻ), vì ta không có thẻ giả thật. Nói đúng như vậy với cô.

## 8. Điều chưa chắc chắn, nói thật với cô nếu bị hỏi

* **Chưa chạy applet mới trên JCIDE hay thẻ thật ở máy này.** Applet cũ đã chạy JCIDE ngày 02/12; bản 18/12 (đã thêm PBKDF2, escrow, số thẻ…) mới chạy trên jCardSim, và đã qua CAP + verifier 0 lỗi. Hai bước **JC1** (20/12) và **JC2** (31/12) trong [../README.md](../README.md) là để làm việc đó. Chỉ chuyển sang `pcsc` nếu JC1/JC2 đạt.
* Đo tốc độ trên **thẻ thật** chưa có: số liệu 0,27–0,32 ms mỗi lần thử PBKDF2 là **trên máy tính**, không phải trên thẻ.
* Nút "Điền dữ liệu mẫu" chọn ngẫu nhiên; không có sinh viên mẫu "định sẵn" trong CSDL (chỉ 3 tài khoản và 3 phòng).

## 9. Tự kiểm tra

1. Đồng hồ: bước nào dài nhất, bước nào cắt đầu tiên khi trễ giờ? *(B4, 2:15; cắt B10 trước, rồi B8.)*
2. Vì sao thu ngân là nơi **hay nhất** để cho cô thấy mã `6986`? *(Màn Thu ngân và Điểm danh không bắt PIN qua `Page.withPin`, nên chính thẻ trả `6986` và dòng `<< 69 86` hiện trong nhật ký; ở chế độ sinh viên phần mềm đã chặn trước bằng hộp "Đổi PIN lần đầu".)*
3. Sau khi sửa `rsa_exponent`, phần mềm nói gì và vì sao ta phải **trả lại ngay**? *("THẺ GIẢ" / "Không xác thực được"; nếu quên trả thì thẻ thật bị coi giả ở các bước sau.)*
4. Vì sao sau B8 không được quay lại thao tác trên thẻ B3? *(Trong jCardSim, bước cấp hàng loạt thay thẻ đang cắm bằng thẻ trắng mới.)*
5. Hai file nào **phải** sao lưu trước buổi demo? *(`escrow.key` và file cấu hình `app.local.properties`; mất `escrow.key` là mất khả năng cấp lại PIN cho thẻ cũ.)*
6. PIN quản trị thẻ của buổi demo là gì, và nút nào **không** điền nó? *(`87654321`; "Điền dữ liệu mẫu".)*
