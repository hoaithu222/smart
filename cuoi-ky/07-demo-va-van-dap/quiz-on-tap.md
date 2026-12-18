# Quiz ôn tập: 40 câu 4 đáp án, mẹo làm nhanh, bảng cần thuộc

> Cô cho **quiz khoảng 40 câu, 30 phút, làm trên wifi trường** vào ngày **28/12 hoặc 30/12** (chờ cô chốt). 30 phút cho 40 câu là **45 giây một câu**, nên phải **thuộc** các con số và mã trạng thái, không kịp tính. File này gồm: 40 câu tự luyện (đáp án ở cuối, **che lại khi làm**), mẹo làm nhanh, và **một trang "bảng cần thuộc"**.
>
> Cơ cấu 40 câu: câu 1–16 Java Card, APDU, mã SW; câu 17–30 mật mã (AES, RSA, SHA, PBKDF2, DEK/KEK); câu 31–40 riêng đồ án. Mọi câu đã đối chiếu với code ngày 18/12/2026. Đáp án A, B, C, D mỗi chữ đúng 10 lần.

Quay lại: [README 07](README.md) · [Kịch bản demo](kich-ban-demo.md) · [45 câu vấn đáp](van-dap-45-cau.md) · Kiến thức nền: [../../kien-thuc/README.md](../../kien-thuc/README.md)

## 1. Mẹo làm quiz 30 phút

| # | Mẹo | Vì sao |
|---|---|---|
| 1 | Đăng nhập wifi trường và mở sẵn trang quiz **10 phút trước giờ**, kiểm pin máy và dây sạc | Wifi trường hay chập chờn; mất 2 phút vào lại là mất 3 câu |
| 2 | **Đọc hết 4 đáp án** rồi mới chọn; đừng chốt khi thấy đáp án đầu có vẻ đúng | Câu bẫy thường để đáp án "gần đúng" ở A hoặc B |
| 3 | Gặp **mã SW** thì nhẩm bảng 3 nhóm: `63Cx` = sai còn x lần · `69xx` = điều kiện/bảo mật · `6Axx` = dữ liệu/tham số | Mỗi câu SW còn 20 giây |
| 4 | Chữ **"luôn", "không bao giờ", "chỉ"** trong đáp án: thường sai, kiểm kỹ | Trong mật mã hiếm có "luôn" |
| 5 | **Loại trừ** hai đáp án sai trước, rồi chọn trong hai đáp án còn lại | Tăng xác suất ngay cả khi không nhớ |
| 6 | Câu mất quá **1 phút** thì đánh dấu, bỏ qua, quay lại sau | 40 câu × 45 giây: không có thời gian cho một câu |
| 7 | **Chừa 3 phút cuối** để rà câu đã đánh dấu và để kiểm đã **bấm nộp** | Có nhóm quên nộp vì hết giờ |
| 8 | Với câu con số của đồ án (3, 5, 1000, 10000, 240, 480…) dùng **bảng ở mục 4** | Đây là những câu ăn chắc |
| 9 | Câu "AES-128 khóa dài bao nhiêu" kiểu cơ bản: **16 byte = 128 bit**, đừng nhầm bit và byte | Hay bị nhầm khi đọc nhanh |
| 10 | Phân biệt **"khóa riêng ký, khóa công khai kiểm"** và **"khóa công khai mã hóa, khóa riêng giải mã"** | Câu RSA luôn có bẫy đảo ngược |

## 2. Bốn mươi câu

### Phần A. Java Card, APDU, mã trạng thái (câu 1–16)

**Câu 1.** Cấu trúc một APDU **lệnh** (từ máy gửi thẻ) là:
A. INS CLA P1 P2 Data
B. CLA INS P1 P2 [Lc Data] [Le]
C. SW1 SW2 Data
D. AID RID PIX

**Câu 2.** Byte CLA mà đồ án dùng cho mọi lệnh riêng của applet là:
A. `00`
B. `80`
C. `A0`
D. `B0`

**Câu 3.** Mã SW báo thẻ xử lý lệnh **thành công** là:
A. `90 00`
B. `61 00`
C. `63 00`
D. `6F 00`

**Câu 4.** SW `6D00` nghĩa là:
A. Sai độ dài dữ liệu (Lc)
B. CLA không được hỗ trợ
C. INS (mã lệnh) không được hỗ trợ
D. Chưa xác thực

**Câu 5.** Trong đồ án, SW `6982` (security status not satisfied) xuất hiện khi:
A. PIN nhập sai ba lần
B. Thẻ đang ở trạng thái LOCKED
C. Gọi lệnh cần quyền mà chưa xác thực (chưa nhập PIN hoặc PIN quản trị)
D. Chưa đổi PIN lần đầu

**Câu 6.** Thẻ trả `63 C2` nghĩa là:
A. Sai mã, còn 2 lần thử
B. Còn 12 lần thử
C. Thẻ bị khóa
D. Thành công, 2 byte dữ liệu

**Câu 7.** Trong đồ án, SW `6983` được dùng cho trường hợp:
A. Chưa đổi PIN lần đầu
B. Cả thẻ bị khóa
C. Sai PUK quản trị
D. Mã bí mật (PIN/PUK) đã bị khóa do nhập sai quá số lần

**Câu 8.** Trong đồ án, SW `6400` nghĩa là:
A. PIN sinh viên bị khóa
B. Cả thẻ đang ở trạng thái LOCKED
C. Khóa khôi phục (escrow) sai
D. Vượt trần số dư

**Câu 9.** Trong đồ án, SW `6986` nghĩa là:
A. Phải đổi PIN ban đầu trước khi dùng chức năng này
B. Khóa khôi phục sai
C. Số dư không đủ
D. Vượt trần số dư

**Câu 10.** Thẻ trả `6984` khi:
A. Số dư không đủ
B. PIN mới quá yếu
C. Khóa khôi phục gửi xuống không đúng với thẻ này
D. Thẻ đang bị khóa

**Câu 11.** Điều nào ĐÚNG khi viết applet Java Card 2.2.2 như đồ án?
A. Dùng `int` thoải mái cho mọi biến
B. Dùng `new` để cấp phát mảng ngay trong hàm xử lý lệnh
C. Dùng `String` để ghép thông báo
D. Cấp phát mọi mảng trong hàm tạo, dùng `byte`/`short` và ép kiểu `(short)`

**Câu 12.** Để nhiều thay đổi trong EEPROM (ví dụ bọc lại DEK, đổi PIN, đặt cờ) **cùng thành công hoặc cùng hủy**, applet dùng:
A. `Util.arrayFill`
B. `JCSystem.beginTransaction()` và `commitTransaction()`
C. `deselect()`
D. `OwnerPIN.reset()`

**Câu 13.** AID **applet** của đồ án là:
A. `4B 4D 41 53 56 01`
B. `4B 4D 41 53 56 01 01`
C. `A0 00 00 00 62 03 01`
D. `B0 00 00 00 00`

**Câu 14.** Máy tính ghi/đọc dữ liệu thẻ theo khối tối đa bao nhiêu byte mỗi lệnh (`CHUNK`)?
A. 128
B. 255
C. 240
D. 256

**Câu 15.** Hàm `deselect()` của applet đồ án làm gì?
A. Bỏ cờ đã xác thực (PIN, PUK, quản trị) và xóa khóa phiên DEK/KEK
B. Xóa toàn bộ dữ liệu thẻ
C. Xóa khóa riêng RSA
D. Chuyển thẻ sang LOCKED

**Câu 16.** Kiểu số nguyên mặc định dùng trong applet Java Card 2.2.2 là:
A. `int` 32 bit
B. `long` 64 bit
C. `float`
D. `short` 16 bit (và `byte`)

### Phần B. Mật mã (câu 17–30)

**Câu 17.** Khóa AES-128 dài:
A. 8 byte
B. 12 byte
C. 32 byte
D. 16 byte

**Câu 18.** Kích thước **khối** của AES là:
A. 64 bit
B. 128 bit
C. 256 bit
D. Bằng độ dài khóa

**Câu 19.** CBC khác ECB ở chỗ:
A. CBC không cần khóa
B. ECB an toàn hơn CBC cho dữ liệu dài
C. CBC dùng IV và xích bản mã khối trước vào khối sau, nên cùng bản rõ cho bản mã khác nhau
D. Chỉ khác về tốc độ

**Câu 20.** Đệm theo ISO 9797-1 phương pháp 2 (hàm `CardCrypto.pad` của đồ án) là:
A. Thêm byte `0x80` rồi các byte `00` cho đủ bội 16 (luôn thêm ít nhất 1 byte)
B. Thêm toàn byte `00`
C. Thêm các byte có giá trị bằng số byte thiếu (PKCS#7)
D. Không đệm gì

**Câu 21.** Với chữ ký số RSA:
A. Khóa riêng ký, khóa công khai kiểm
B. Khóa công khai ký, khóa riêng kiểm
C. Dùng cùng một khóa AES cho cả hai
D. Chỉ cần băm, không cần khóa

**Câu 22.** Vì sao challenge trong xác thực thẻ phải **ngẫu nhiên mới mỗi lần**?
A. Để chữ ký ngắn hơn
B. Để thẻ chạy nhanh hơn
C. Để đổi khóa RSA mỗi lần
D. Để chống phát lại (replay) một chữ ký cũ

**Câu 23.** SHA-256 cho ra giá trị băm dài:
A. 20 byte
B. 32 byte
C. 16 byte
D. 64 byte

**Câu 24.** Mục đích chính của PBKDF2 so với băm SHA-256 **một lần** là:
A. Mã hóa PIN để sau này giải mã lại
B. Rút ngắn PIN
C. Làm mỗi lần thử mật khẩu tốn kém hơn nhờ salt và nhiều vòng lặp
D. Thay thế RSA

**Câu 25.** Về **salt** trong KDF, câu nào đúng?
A. Phải giữ bí mật tuyệt đối
B. Dùng chung một salt cho cả hệ thống
C. Không cần bí mật nhưng phải khác nhau (giữa thẻ, giữa vai trò) để không dùng được bảng dò chung
D. Là khóa AES

**Câu 26.** Tăng **số vòng** PBKDF2 thì:
A. Kẻ dò mật khẩu chậm hơn, nhưng người dùng cũng đợi lâu hơn
B. Khóa DK ngắn hơn
C. Salt dài hơn
D. PIN đúng bị coi là sai

**Câu 27.** **DEK** trong đồ án là:
A. Khóa dẫn xuất từ PIN
B. Khóa AES ngẫu nhiên mã hóa dữ liệu, được bọc bằng KEK
C. Khóa công khai RSA
D. Khóa trường `escrow.key`

**Câu 28.** Nhờ mô hình DEK/KEK, khi sinh viên đổi PIN:
A. Phải mã lại toàn bộ ảnh
B. Mất dữ liệu cũ
C. Phải sinh cặp khóa RSA mới
D. Chỉ bọc lại DEK bằng KEK mới, dữ liệu không bị đụng vào

**Câu 29.** **Escrow** (khóa khôi phục) dùng trong tình huống:
A. Sai PIN lần đầu
B. Quên cả PIN lẫn PUK, quản trị cấp lại PIN
C. Đổi PIN lần đầu
D. Xác thực thẻ bằng RSA

**Câu 30.** Ảnh trong CSDL dùng **AES-GCM** (không dùng CBC trần). Ưu điểm chính của GCM là:
A. Nhanh gấp đôi
B. Không cần IV
C. Khóa ngắn hơn
D. Có xác thực (phát hiện dữ liệu bị sửa) nhờ thẻ xác thực 16 byte

### Phần C. Riêng đồ án (câu 31–40)

**Câu 31.** Sinh viên nhập sai PIN lần thứ **ba** liên tiếp, thẻ trả:
A. `69 83`
B. `63 C0`
C. `69 82`
D. `6A 80`

**Câu 32.** PUK sinh viên được thử tối đa:
A. 3 lần
B. 10 lần
C. 5 lần
D. Không giới hạn

**Câu 33.** **PUK quản trị** của thẻ trong đồ án:
A. Có 3 lần thử, đếm bằng `OwnerPIN`
B. Có 5 lần thử
C. Tối thiểu 4 ký tự
D. Tối thiểu 12 ký tự, không có bộ đếm, sai thì trả `6300`

**Câu 34.** Số thẻ của đồ án có dạng:
A. `KMA-yyyyMMdd-NNNNNN`, ví dụ `KMA-20261218-000001`
B. `KMA-NNNNNN-yyyy`
C. `SV` cộng mã sinh viên
D. Một UUID ngẫu nhiên

**Câu 35.** Hai trường nào **chỉ lưu trong CSDL**, không ghi lên thẻ?
A. Họ tên và ngày sinh
B. Số điện thoại và email
C. Số CCCD và địa chỉ thường trú
D. Lớp và khóa học

**Câu 36.** Vai trò nào được **phát hành thẻ**?
A. Mọi vai trò
B. Chỉ Quản trị
C. Thu ngân
D. Giảng viên

**Câu 37.** Ảnh trong cột `anh` của CSDL bắt đầu bằng 4 byte (chữ):
A. `SBC1`
B. `FFD8`
C. `PNG1`
D. `KMA1`

**Câu 38.** Khi xác thực thẻ bằng RSA, máy tính kiểm chữ ký bằng khóa công khai lấy từ:
A. Chính thẻ đang cắm
B. Khóa trường `escrow.key`
C. CSDL
D. Người dùng nhập tay

**Câu 39.** Số vòng PBKDF2 **mặc định** và **trần** của đồ án là:
A. 100 và 1000
B. 1000 và 10000
C. 10000 và 100000
D. 500 và 5000

**Câu 40.** Trong lệnh `INIT_CARD`, thứ **ghi sau cùng** là gì và vì sao?
A. Khóa riêng RSA, để chữ ký sẵn sàng
B. Salt, để tính PIN
C. PIN, để thẻ dùng được
D. Trạng thái `ACTIVE`, để thẻ ghi dở (rút giữa chừng) vẫn là thẻ trắng, làm lại được

## 3. Đáp án và giải thích

> Tự chấm: đếm số câu đúng. **≥ 36/40** là yên tâm; 30–35 ôn lại bảng mục 4; dưới 30 làm lại sau khi đọc [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) và [../04-pin-vong-doi/README.md](../04-pin-vong-doi/README.md).

| Câu | Đáp án | Giải thích một dòng | Xem ở |
|---|---|---|---|
| 1 | **B** | APDU lệnh: `CLA INS P1 P2`, tùy chọn `Lc` + dữ liệu, tùy chọn `Le`. C là dạng trả lời (dữ liệu + SW) | ISO 7816-4 |
| 2 | **D** | `CLA_SV = 0xB0` (theo ví dụ "Hướng dẫn kết nối" của cô) | `StudentCard.java` |
| 3 | **A** | `9000` là thành công; `6100` là "còn dữ liệu để lấy", `6F00` là lỗi không xác định | ISO 7816-4 |
| 4 | **C** | `6D00` INS không hỗ trợ; `6E00` mới là CLA không hỗ trợ; `6700` sai độ dài | `DeepTest` "240 mã INS không dùng đều trả 6D00" |
| 5 | **C** | `requireAdmin`/`requireSession` ném `6982` nếu chưa xác thực. Thẻ LOCKED là `6400`; chưa đổi PIN là `6986` | `StudentCard.requireSession` |
| 6 | **A** | `63Cx` = sai mã, còn **x** lần; `63C2` = còn 2 | `throwWrongSecret` |
| 7 | **D** | `6983` = mã bí mật (PIN/PUK) đã bị khóa do hết lượt. Sai PUK quản trị là `6300` | `SW_SECRET_BLOCKED` |
| 8 | **B** | `6400` = `SW_CARD_LOCKED`: cả thẻ LOCKED, chỉ còn bốn lệnh quản trị | `process()` |
| 9 | **A** | `6986` = `SW_PIN_MUST_CHANGE`: mã riêng của nhóm (nhóm 69xx) | `requireActivated` |
| 10 | **C** | `6984` = `SW_ESCROW_WRONG`: thẻ kiểm `H('E'‖RK)` **trước** khi mở DEK | `resetPinEscrow` |
| 11 | **D** | Java Card 2.2.2 không `int`/`String`, không cấp phát lúc chạy; mọi mảng `new` ở hàm tạo | `StudentCard` hàm tạo |
| 12 | **B** | `beginTransaction`/`commitTransaction` bọc các lần ghi bền (PBKDF2 chạy **ngoài** giao dịch) | `rewrapDekWithNewPin` |
| 13 | **B** | Applet AID `4B 4D 41 53 56 01 01` ("KMASV" + 01 01); A là AID **gói** (package) | đầu `StudentCard.java` |
| 14 | **C** | `CHUNK = 240`: bội 16 lớn nhất không vượt 255 (APDU ngắn tối đa 255 byte dữ liệu; AES cần bội 16) | `CardClient.CHUNK` |
| 15 | **A** | `deselect()` bỏ cờ xác thực và xóa khóa phiên; **không** xóa dữ liệu | `StudentCard.deselect` |
| 16 | **D** | Java Card 2.2.2: `byte`/`short`; cộng hai `short` phải ép lại `(short)` | |
| 17 | **D** | 128 bit = 16 byte | |
| 18 | **B** | Khối AES luôn 128 bit, không phụ thuộc độ dài khóa | |
| 19 | **C** | CBC xích khối trước vào khối sau và dùng IV; ECB cùng bản rõ ra cùng bản mã (lộ quy luật) | [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) |
| 20 | **A** | ISO 9797-1 M2: `0x80` rồi `00…`; PKCS#7 là phương án C | `CardCrypto.pad` |
| 21 | **A** | Khóa **riêng** ký, khóa **công khai** kiểm. Thẻ giữ khóa riêng và không bao giờ đưa ra | `authCard` |
| 22 | **D** | Challenge mới mỗi lần ⇒ không dùng lại được chữ ký cũ | `CardClient.authenticate` |
| 23 | **B** | SHA-256 = 32 byte (256 bit); SHA-1 mới là 20 | |
| 24 | **C** | PBKDF2 = salt + nhiều vòng HMAC ⇒ mỗi lần thử đắt hơn; **không** để giải mã lại PIN | `deriveDk` |
| 25 | **C** | Salt không cần bí mật, cần **khác nhau**: đồ án dùng `salt_thẻ(16) ‖ byte vai trò` | `StudentCard` dòng 105–107 |
| 26 | **A** | Nhiều vòng ⇒ kẻ dò chậm hơn nhưng nhập PIN cũng lâu hơn: nên có trần `KDF_ITER_MAX` | |
| 27 | **B** | DEK ngẫu nhiên 16 byte, sinh trên thẻ, mã hóa dữ liệu; bị bọc bởi KEK(PIN)/KEK(PUK)/RK | `initCard` |
| 28 | **D** | Chỉ bọc lại 16 byte DEK; ảnh không bị mã lại | `rewrapDekWithNewPin` |
| 29 | **B** | Escrow = đường quản trị khi quên **cả** PIN và PUK; dữ liệu giữ nguyên | `resetPinEscrow` |
| 30 | **D** | GCM vừa mã hóa vừa xác thực (thẻ 16 byte, AAD = mã SV); CBC trần không phát hiện sửa | `SchoolKey` |
| 31 | **A** | Dãy `63C2` → `63C1` → `6983` (lần ba) | `FeatureTest` mục khóa PIN |
| 32 | **C** | `PUK_TRY_LIMIT = 5`; PIN sinh viên 3, PIN quản trị 5 | `StudentCard.java` dòng 74–76 |
| 33 | **D** | `ADMIN_PUK_MIN = 12`, không có bộ đếm, sai trả `SW_ADMIN_PUK_WRONG = 6300` | `unblockAdmin` |
| 34 | **A** | `CardNumber`: đơn vị – ngày cấp – số thứ tự 6 chữ số; 19 ký tự | `CardNumber.format` |
| 35 | **C** | `DB_ONLY_TAGS`: CCCD (0x21), THUONG_TRU (0x22) | `ProfileTlv` |
| 36 | **B** | `ISSUE_CARD` và `BATCH_ISSUE` chỉ có trong tập của quản trị | `Permissions` |
| 37 | **A** | `"SBC1" ‖ IV(12) ‖ AES-GCM(ảnh)`; hex `53424331` | `SchoolKey`, demo B9 |
| 38 | **C** | Khóa công khai lấy từ **CSDL**; lấy từ thẻ thì thẻ giả tự khai khóa của nó | `CardClient.authenticate` |
| 39 | **B** | `KDF_ITER_DEFAULT = 1000`, `KDF_ITER_MAX = 10000` | `StudentCard.java` dòng 115–116 |
| 40 | **D** | `state = STATE_ACTIVE` đặt sau cùng trong `initCard`: rút thẻ giữa chừng thì vẫn BLANK | `initCard` |

## 4. Bảng cần thuộc (một trang, in ra giấy)

![Hình 4. Một trang cần thuộc: chuỗi khóa, mã lệnh, mã trạng thái](hinh/h04-mot-trang-can-thuoc.svg)

### 4.1. Chuỗi khóa (thuộc lòng cả chuỗi)

| Thành phần | Công thức | Ở đâu |
|---|---|---|
| Khóa dẫn xuất | `DK = PBKDF2-HMAC-SHA256(PIN, salt(16) ‖ vai trò, số vòng)`, 32 byte | tính trên thẻ khi gặp PIN/PUK |
| Vai trò | `'N'` PIN `0x4E` · `'U'` PUK `0x55` · `'A'` PIN quản trị `0x41` · `'B'` PUK quản trị `0x42` | hằng `ROLE_*` |
| Giá trị kiểm | `H('P' ‖ DK)` nạp vào `OwnerPIN` | EEPROM |
| KEK | `H('K' ‖ DK)[0..16]` | RAM, chỉ lúc dùng |
| DEK | 16 byte ngẫu nhiên sinh trên thẻ lúc `INIT_CARD` | `dek` (khóa phiên, xóa khi deselect) |
| Ba bản bọc DEK | `dekByPin = AES-ECB(KEK_PIN, DEK)` · `dekByPuk` · `dekByEsc = AES-ECB(RK, DEK)` | EEPROM |
| Khóa khôi phục | `RK = HMAC-SHA256(K_trường, "ESC1" ‖ "\|" ‖ số thẻ ‖ "\|" ‖ nonce)[0..16]` | **tính lại** từ `escrow.key`, **không lưu** |
| Kiểm RK | `escCheck = H('E' ‖ RK)` | EEPROM của thẻ |
| Mã dữ liệu | AES-128-CBC; IV khối i = IV gốc, byte cuối XOR i; đệm ISO 9797-1 M2 | thẻ |
| Xác thực thẻ | thẻ ký `0x41 ‖ độ dài mã ‖ mã thẻ ‖ challenge(16)` bằng RSA-1024 SHA1withRSA PKCS#1 | máy kiểm bằng khóa công khai **trong CSDL** |
| Ảnh trong CSDL | `"SBC1" ‖ IV(12) ‖ AES-GCM(ảnh)+thẻ(16)`, AAD = mã SV; khóa = `HMAC-SHA256(K_trường, "PHOTO1")[0..16]` | cột `anh` |

### 4.2. Mã lệnh INS (CLA = `B0`)

| INS | Tên | INS | Tên |
|---|---|---|---|
| `10` | GET_STATUS | `40` | WRITE_OBJ |
| `20` | VERIFY_ADMIN | `41` | READ_OBJ |
| `21` | VERIFY_PIN | `50` | GET_BALANCE |
| `22` | CHANGE_PIN | `51` | TOPUP |
| `23` | UNBLOCK_PIN (bằng PUK) | `52` | PAY |
| `24` | UNBLOCK_ADMIN | `53` | GET_LOG |
| `25` | RESET_PIN_ESCROW | `60` | CHECK_IN |
| `30` | INIT_CARD | `31` | GET_PUBKEY |
| `32` | AUTH_CARD (ký challenge) | `33` | SET_LOCK (P1 `01` khóa, `00` mở) |

### 4.3. Mã trạng thái SW

| SW | Nghĩa trong đồ án |
|---|---|
| `9000` | Thành công |
| `63Cx` | Sai mã, còn **x** lần thử (`63C2` còn 2) |
| `6300` | PUK quản trị sai (không đếm lần) |
| `6400` | **Cả thẻ** LOCKED |
| `6700` | Sai độ dài (ví dụ ghi vượt ô nhớ) |
| `6982` | Chưa xác thực |
| `6983` | Mã bí mật (PIN/PUK) **bị khóa** |
| `6984` | Khóa khôi phục (escrow) sai |
| `6985` | Điều kiện chưa thỏa (ví dụ lệnh gọi sai trạng thái thẻ, thẻ không có escrow mà đòi cấp lại PIN) |
| `6986` | **Phải đổi PIN lần đầu** |
| `6A80` | Dữ liệu sai (ví dụ PIN mới trùng PIN cũ lúc đổi lần đầu) |
| `6A83` / `6A84` / `6A85` | Số tiền không hợp lệ / vượt trần số dư / không đủ số dư |
| `6B00` | Sai P1 P2 (ví dụ ghi khối không nối tiếp) |
| `6D00` / `6E00` | INS / CLA không hỗ trợ |

### 4.4. Các con số

| Giá trị | Số |
|---|---|
| Lần sai PIN sinh viên / PUK sinh viên / PIN quản trị | **3 / 5 / 5** |
| PUK quản trị | tối thiểu **12** ký tự, **không đếm** |
| Độ dài PIN/PUK thẻ chấp nhận | **4–16** (phần mềm mặc định PIN 6 số, PUK 8 số) |
| Salt / DK / KEK / DEK / RK / khối AES | **16 / 32 / 16 / 16 / 16 / 16** byte |
| Số vòng PBKDF2 mặc định / trần | **1000 / 10000** |
| RSA | **1024** bit; chữ ký 128 byte; challenge 16 byte |
| Khối ghi (`CHUNK`) | **240** byte |
| Ô nhớ INFO / CONTACT / PHOTO | **480 / 240 / 7680** byte |
| Nhật ký giao dịch trên thẻ | **10** dòng × **12** byte |
| Trần số dư | **30000** nghìn đồng; nạp tối đa mỗi lần (`app.topup.max`) **5000** |
| Số thẻ | `KMA-yyyyMMdd-NNNNNN`, 19 ký tự; tối đa 24 (`CARD_NO_MAX`) |
| Ảnh lên thẻ | JPEG ≤ **7600** byte, **120×160**; ảnh vào = JPEG/PNG, ≤ 8 MB, ≥ 60×80 |
| Ảnh trong CSDL | JPEG + **32** byte (4 + 12 + 16) |
| Trạng thái thẻ | `0` BLANK · `1` ACTIVE · `2` LOCKED |
| Cờ GET_STATUS | `01` admin đã xác thực · `02` có phiên PIN · `04` phải đổi PIN · `08` có escrow |
| Số màn hình | quản trị **11** · thu ngân **3** · giảng viên **2** · sinh viên **4** (16 chức năng) |
| CAP | **9324** byte, Java Card 2.2.2, 0 lỗi |
| Tài khoản mẫu / PIN quản trị thẻ | `admin/admin@123`, `thungan/thungan@123`, `gv/gv@123` · `87654321` |

### 4.5. Cách nhớ nhanh

* **3 – 5 – 5**: PIN sinh viên 3, PUK sinh viên 5, PIN quản trị 5; PUK quản trị không đếm.
* **Bốn mã 69xx**: `6982` chưa xác thực, `6983` bí mật bị khóa, `6985` điều kiện chưa thỏa, `6986` phải đổi PIN. Và **`6400`** là cả thẻ khóa.
* **Ba bản bọc DEK**: PIN, PUK, escrow. Đổi PIN: bọc lại 1 bản.
* **Ghi sau cùng**: `state = ACTIVE`.
* **Khóa công khai tin ở CSDL**, không tin ở thẻ.
* **RK không lưu**; thẻ chỉ giữ `H('E'‖RK)`.

## 5. Tự kiểm tra

1. Một câu quiz hỏi "SW nào báo PIN bị khóa vĩnh viễn do sai quá số lần": bạn chọn `6983` hay `6400`? *(`6983`; `6400` là cả thẻ LOCKED.)*
2. 30 phút cho 40 câu là bao nhiêu giây một câu, và bạn dành 3 phút cuối làm gì? *(45 giây; rà câu đánh dấu và bấm nộp.)*
3. Nêu công thức `KEK` và nói KEK được dùng để làm gì. *(`H('K'‖DK)[0..16]`, bọc DEK.)*
4. Vì sao đáp án câu 38 là CSDL mà không phải thẻ? *(Thẻ giả tự khai khóa công khai của nó.)*
5. Khối ghi 240 byte đến từ đâu? *(Bội của 16 lớn nhất không vượt 255.)*
6. `6D00` và `6E00` hay bị nhầm. Cặp nào là INS, cặp nào là CLA? *(`6D00` = INS không hỗ trợ, `6E00` = CLA không hỗ trợ; học thuộc cặp, vì thứ tự ngược với thứ tự byte CLA rồi INS trong lệnh.)*
