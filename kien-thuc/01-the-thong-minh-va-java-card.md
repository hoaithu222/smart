# 01 · Thẻ thông minh và Java Card: từ con chip tới một lệnh APDU

> Nguồn chính: bài 1 (tổng quan thẻ), bài 2 (Java Card), bài 3 (ngôn ngữ), bài 4 (API) của cô trong [smart/docs/](../smart/docs/README.md). Chỗ ghi **[Thêm]** là kiến thức ngoài tài liệu (đặc tả ISO 7816, Java Card, GlobalPlatform).
> Mục tiêu: hiểu **vì sao** thẻ thông minh làm được việc bảo mật mà thẻ từ không làm được, và một lệnh đi từ máy tính vào chip như thế nào.

## 1. Thẻ thông minh là gì, khác gì thẻ từ

| | Thẻ từ (dải từ sau lưng) | Thẻ chip nhớ | **Thẻ chip vi xử lý** (thẻ thông minh) |
|---|---|---|---|
| Chứa | Vài trăm byte ghi trên dải từ | Bộ nhớ, đôi khi có khóa bảo vệ đơn giản | CPU, RAM, ROM, EEPROM, **bộ đồng xử lý mật mã** |
| Đọc ra | Ai có đầu đọc cũng đọc, chép được | Tùy loại | **Không đọc thẳng bộ nhớ được**: chỉ hỏi qua lệnh, chip tự quyết trả gì |
| Xử lý tại chỗ | Không | Rất ít | **Có**: kiểm PIN, mã hóa, ký số **ngay trong chip** |
| Làm giả | Dễ (chép dải từ) | Tùy | Khó: bí mật không ra khỏi chip |

Ý cốt lõi: **thẻ thông minh là một máy tính nhỏ biết giữ bí mật**. Máy tính bên ngoài không "đọc" thẻ mà **ra lệnh** cho thẻ; thẻ chạy chương trình của nó rồi trả lời. Mọi tính năng bảo mật của đề tài đều dựa vào điều này: PIN được so **trong chip**, khóa AES và khóa RSA **không rời chip**.

### 1.1 Phần cứng (bài 1 slide 17–24)

```text
┌──────────────── chip ────────────────┐
│ CPU 8 bit (thường 6805 / 8051, ≤ 5 MHz; loại cao cấp nhân xung tới 40 MHz)
│ Bộ đồng xử lý mật mã  ← phép tính số lớn cho RSA, AES nhanh
│ ROM    : hệ điều hành, máy ảo Java Card, thư viện (ghi lúc sản xuất)
│ EEPROM : applet + dữ liệu BỀN (giữ khi mất điện, ghi chậm, số lần ghi có hạn)
│ RAM    : dữ liệu TẠM, ngăn xếp, bộ đệm APDU (mất khi mất điện)
│ I/O    : 8 tiếp điểm (Vcc, RST, CLK, GND, Vpp, I/O, RFU) hoặc ăng-ten (không tiếp xúc)
└──────────────────────────────────────┘
```

![Hình 1. Bên trong một thẻ thông minh](hinh/h01-cau-truc-chip.svg)

*Hình 1. Sáu khối của chip và dữ liệu đề tài nằm ở khối nào. Chú thích chi tiết: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-1-bên-trong-một-thẻ-thông-minh).*

Thẻ **không có pin, không có đồng hồ**: chỉ chạy khi cắm vào đầu đọc. Rút ra = mất điện giữa chừng → cần **giao dịch** (bài 3 thực hành) để dữ liệu không nửa vời. Không có đồng hồ → thời gian trong biên nhận của đề tài phải do máy tính gửi xuống.

### 1.2 Phân loại

| Theo | Loại | Ví dụ |
|---|---|---|
| Chip | Chip nhớ / chip vi xử lý | thẻ điện thoại cũ / thẻ ngân hàng, SIM |
| Cách giao tiếp | Tiếp xúc (ISO 7816) / không tiếp xúc (ISO 14443, NFC) / giao diện kép | SIM / thẻ xe buýt, căn cước gắn chip / thẻ ngân hàng có biểu tượng sóng |

Đề tài dùng thẻ **tiếp xúc**, giả lập bằng đầu đọc ảo của JCIDE.

## 2. Java Card: chạy Java trên con chip

### 2.1 Vì sao cần Java Card (bài 2)

Trước đây mỗi hãng thẻ một hệ điều hành, viết ứng dụng phải viết lại cho từng loại chip. Java Card cho một **máy ảo** chung: viết một lần, chạy trên mọi thẻ Java Card. Một thẻ chứa được **nhiều ứng dụng (applet)** của nhiều đơn vị, cách nhau bằng **tường lửa**.

| Phiên bản (bài 2) | Thêm gì |
|---|---|
| 2.1.1 (2000) | thư viện mật mã |
| 2.2 (2002) | thêm mật mã, quản lý bộ nhớ |
| **2.2.2 (2006)** | **hàm băm** (SHA-256), APDU mở rộng — **bản môn học dùng** |
| 3.0.x (2009–2015) | thêm mật mã (AES tự đệm, RSA + SHA-256…) |
| 3.1 (2018) | thêm mật mã |

### 2.2 Giới hạn ngôn ngữ (bài 3)

| Không có | Vì sao | Hệ quả trong mã |
|---|---|---|
| `int` (bắt buộc), `long`, `float`, `double`, `String` | CPU 8/16 bit, bộ nhớ nhỏ | Mọi phép tính ép `(short)`; tiền tính bằng `short` (nghìn đồng); chuỗi là mảng byte |
| Mảng nhiều chiều, luồng, trình gom rác bảo đảm | Đơn giản hóa máy ảo | Cấp phát hết trong hàm tạo (bài 4 thực hành) |
| `@Override`, generics | biên dịch ở mức Java 1.5 trở xuống | JCIDE build `-source 1.5` |

### 2.3 Từ mã nguồn tới applet chạy trên thẻ

```text
StudentCard.java ──javac (-source 1.5)──▶ .class ──bộ chuyển đổi (converter)──▶ .cap + .exp
     ──bộ kiểm (verifier)──▶ nạp CAP lên thẻ ──cài đặt: install(tham số)──▶ applet sống trên thẻ
```

JCIDE làm hết chuỗi này khi bấm Build và Run. Bộ chuyển đổi kiểm luật Java Card (không `int`…), in `conversion completed with 0 errors and 0 warnings`.

### 2.4 JCRE: môi trường chạy trên thẻ

JCRE = máy ảo + thư viện + dịch vụ hệ thống. Ba tính năng bổ sung mà Java thường không có (bài 2):

| Tính năng | Giải quyết | Bài thực hành |
|---|---|---|
| Đối tượng **bền** / **tạm** | Dữ liệu nào sống qua mất điện, dữ liệu nào phải mất | TH2 |
| Thao tác **nguyên tử**, **giao dịch** | Rút thẻ giữa chừng không để dữ liệu nửa cũ nửa mới | TH3 |
| **Tường lửa** applet, **chia sẻ** qua `Shareable` | Nhiều applet trên một thẻ không đọc trộm nhau | TH5 |

## 3. Vòng đời một applet

```text
CÀI (một lần)       install(bArray, off, len) → hàm tạo: kiểm tham số, tạo MỌI đối tượng → register(AID)
CHỌN (mỗi phiên)    SELECT <AID>  → JCRE gọi select() rồi process(lệnh SELECT)
DÙNG (nhiều lần)    mỗi APDU       → process(apdu)
BỎ CHỌN             chọn applet khác / chọn lại / rút thẻ → deselect() (khi còn điện)
```

AID (định danh applet) dài 5–16 byte = RID 5 byte (mã nhà cung cấp, đăng ký theo ISO 7816-5) + PIX. Đề tài: `4B 4D 41 53 56 01 01` ("KMASV" + 01 01, không phải RID đăng ký, chỉ để học). Chi tiết cài đặt và AID: [bao-cao/thuc-hanh/th4-install-aid.md](../bao-cao/thuc-hanh/th4-install-aid.md).

## 4. APDU: ngôn ngữ giữa máy tính và thẻ

```text
Lệnh   : CLA INS P1 P2 [Lc Data] [Le]          Phản hồi : [Data] SW1 SW2
         │   │   └──┘   └─ dữ liệu gửi / độ dài muốn nhận
         │   └─ mã chức năng (đề tài: 10 trạng thái, 21 kiểm PIN, 40 ghi, 51 nạp…)
         └─ lớp lệnh (đề tài: B0; lệnh chuẩn ISO như SELECT: 00)
```

| SW | Nghĩa |
|---|---|
| `90 00` | thành công |
| `63 Cx` | sai mã, còn x lần |
| `69 82` / `69 83` / `69 85` | chưa xác thực / đã khóa / sai trạng thái |
| `6A 82` | không tìm thấy applet |
| `6D 00` / `6E 00` | sai INS / sai CLA |
| `6F 00` | lỗi lập trình (ngoại lệ không bắt) |

APDU thường: Lc ≤ 255, Le ≤ 256. APDU mở rộng (Java Card ≥ 2.2.2): tới 65 535 byte. Đề tài dùng APDU **thường**, chia ảnh thành khối 240 byte. Chi tiết gửi/nhận dữ liệu: [bao-cao/thuc-hanh/th1-trao-doi-du-lieu.md](../bao-cao/thuc-hanh/th1-trao-doi-du-lieu.md).

## 5. Máy tính nói chuyện với thẻ thế nào (PC/SC)

```text
Phần mềm Java ── javax.smartcardio ── PC/SC (dịch vụ Windows "Smart Card") ── đầu đọc ── thẻ
                                                                              │
JCIDE: "đầu đọc ảo" JAVACOS Virtual Contact Reader 0  ◀── thẻ ảo chạy applet ┘   (bật Enable PCSC Interface)
```

| Lớp | Việc |
|---|---|
| `TerminalFactory`, `CardTerminal` | liệt kê đầu đọc, chờ thẻ |
| `terminal.connect("T=0")` | nối thẻ theo giao thức T=0 (theo byte) / T=1 (theo khối) |
| `CardChannel.transmit(CommandAPDU)` | gửi lệnh, nhận `ResponseAPDU` (tự lấy GET RESPONSE `61 xx` ở T=0) |

Đề tài: [PcscChannel](../code/host/src/sinhvien/host/PcscChannel.java) (thật) hoặc [SimCardChannel](../code/host/src/sinhvien/host/SimCardChannel.java) (thẻ giả lập jCardSim chạy cùng mã applet).

## 6. Một lệnh đi trọn vòng (ví dụ kiểm PIN)

![Hình 2. Một lệnh APDU đi từ nút bấm tới dòng mã trong thẻ](hinh/h02-duong-di-apdu.svg)

*Hình 2. Lệnh đi xuống qua 7 lớp, phản hồi đi lên. Chú thích chi tiết: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-2-một-lệnh-apdu-đi-từ-nút-bấm-tới-dòng-mã-trong-thẻ).*

```text
Phần mềm     B0 21 00 00 06 31 32 33 34 35 36          (PIN "123456")
   │ PC/SC
JCRE         chép 11 byte vào bộ đệm APDU (RAM), gọi StudentCard.process
Applet       CLA đúng? → INS 21 → verifyPin → nhận 6 byte → băm SHA-256('P'‖salt‖PIN) → OwnerPIN.check
             sai  → ISOException(63 C2)        đúng → mở khóa dữ liệu DEK vào RAM
JCRE         đóng gói SW (và dữ liệu nếu có) gửi lại
Phần mềm     63 C2 → "Sai mã, còn 2 lần thử"   /   90 00 → "Đã nhập PIN"
```

Luồng toàn hệ thống: [03-luong-he-thong.md](03-luong-he-thong.md).

## 7. Tự kiểm tra

1. Vì sao thẻ thông minh khó làm giả hơn thẻ từ? Bí mật nằm trong chip, chỉ trả lời qua lệnh; phép mật mã chạy trong chip.
2. Ba loại bộ nhớ chứa gì, cái nào mất khi rút thẻ?
3. Vì sao thẻ cần giao dịch? Không có pin, rút ra là mất điện giữa chừng.
4. Vì sao thời gian biên nhận do máy tính gửi? Thẻ không có đồng hồ.
5. JCRE thêm ba tính năng gì so với Java thường?
6. Từ `.java` tới applet chạy trên thẻ qua những bước nào?
7. `6F 00` nói lên điều gì?
8. Phần mềm của đề tài tìm thấy thẻ ảo JCIDE bằng cách nào?
