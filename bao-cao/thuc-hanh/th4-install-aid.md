# TH4 – Phương thức `install`, tham số cài đặt, AID

> Hỏi đáp 8 câu lý thuyết của cô: [thuc-hanh/TH4-cau-hoi-install.md](../../thuc-hanh/TH4-cau-hoi-install.md). Phân tích mã: [thuc-hanh/phan-tich/th4.md](../../thuc-hanh/phan-tich/th4.md). Đề: [th4-phuong-thuc-install.md](../../smart/docs/th4-phuong-thuc-install.md).
> **[Thêm]** = ngoài tài liệu của cô.

## 1. Cốt lõi của bài

Một file CAP (gói applet) được **viết một lần, cài lên nhiều thẻ, cho nhiều đơn vị**. Bài 4 trả lời ba câu:

1. **Lúc cài** applet làm gì: `install` → hàm tạo → tạo hết đối tượng → `register`.
2. Làm sao **mỗi nơi cài một cấu hình khác** mà không sửa mã: **tham số cài đặt**.
3. Làm sao phân biệt **từng bản cài** trên thẻ: **AID của thể hiện** (Instance AID).

## 2. Vòng đời cài đặt

```text
Nhà viết applet        Đơn vị phát hành (trường, ngân hàng)          Thẻ (JCRE)
build → file CAP ───▶  nạp CAP lên thẻ
                       cài: Instance AID + tham số ─────────────▶  install(bArray, bOffset, bLength)
                                                                      └▶ new Applet(...)  (hàm tạo)
                                                                           1. đọc + KIỂM tham số
                                                                           2. tạo MỌI đối tượng
                                                                           3. register(...)   ← cài thành công tại đây
                       SELECT <Instance AID> ───────────────────▶  select() → process(...)
```

Ngoại lệ (tham số sai, hết bộ nhớ) xảy ra **trước khi `register` xong** → cài thất bại, JCRE thu hồi toàn bộ, không còn applet dở.

## 3. "Khai báo ở đâu cũng được, sao phải tạo lúc cài?"

Đối tượng và mảng tạo **lúc nào cũng được** (trong `process` vẫn biên dịch được). Tài liệu khuyên tạo **trong quá trình khởi tạo** (hàm tạo) vì:

| Lý do | Giải thích | Nếu tạo trong `process` |
|---|---|---|
| Không bao giờ hết bộ nhớ khi đang chạy | Cần bao nhiêu đã giữ chỗ lúc cài | Hết bộ nhớ giữa lúc trừ tiền → lỗi giữa nghiệp vụ |
| Thiếu bộ nhớ thì lộ ngay lúc cài, JCRE dọn sạch | Cài hỏng là hỏng sạch | Applet cài được, chạy một thời gian mới hỏng |
| Không có trình gom rác bảo đảm **[Thêm]** | Xóa đối tượng là tính năng tùy chọn của thẻ | Mỗi APDU tạo mới = rò rỉ EEPROM; mảng tạm tạo mới = rò rỉ RAM |
| Ghi EEPROM chậm | Cấp phát một lần | Mỗi lệnh chậm thêm |
| Dễ kiểm tra dung lượng | Biết trước applet chiếm bao nhiêu | Không đoán được |

Nhưng **không tạo thừa**: bộ nhớ dư là bộ nhớ applet khác không dùng được. Vì vậy cấu hình (số môn thi, kích thước) đưa vào **tham số cài đặt** để cấp **đúng** cỡ (bài tập 4.5: 9 môn → mảng 18 byte).

## 4. Tham số cài đặt

```text
bArray[bOffset ...]:
[Li][Instance AID: Li byte][Lc][thông tin điều khiển: Lc byte][La][dữ liệu của applet: La byte]
```

| Phần | Ai quy định | Applet làm gì |
|---|---|---|
| `Li` + AID | Người cài (Instance AID) | Đưa vào `register(bArray, bOffset+1, Li)` |
| `Lc` + thông tin điều khiển | Trình cài đặt (GlobalPlatform: quyền của applet) **[Thêm]** | **Đọc `Lc` rồi nhảy qua**, đừng giả định bằng 0 |
| `La` + dữ liệu | Người viết applet tự định nghĩa | Kiểm, chép ra mảng của applet (không giữ tham chiếu `bArray`) |

Ví dụ bài 4.4: Instance AID `44 49 45 4D 5F 54 48 49` ("DIEM_THI"), dữ liệu `53 56 30 31 09` ("SV01", 9 môn):

```text
08 44 49 45 4D 5F 54 48 49 | 00 | 05 53 56 30 31 09
Li └────── DIEM_THI ─────┘  Lc   La └ SV01 ┘  số môn
```

## 5. Ba loại AID và chuyện "bán applet cho nhiều đơn vị"

| AID | Định danh | Quyết định khi | Ví dụ đề tài |
|---|---|---|---|
| Package AID | Gói (file CAP) | Build | `4B 4D 41 53 56 01` |
| Applet AID (lớp) | Lớp applet trong CAP, là AID **mặc định** | Build | `4B 4D 41 53 56 01 01` |
| **Instance AID** | **Một bản cài** cụ thể trên thẻ; lệnh SELECT dùng AID này | **Lúc cài** | `4B 4D 41 53 56 01 01` (đặt trùng AID lớp cho đơn giản) |

AID dài 5–16 byte = **RID** 5 byte (mã nhà cung cấp, đăng ký theo ISO/IEC 7816-5) + **PIX** ≤ 11 byte (do nhà cung cấp tự đặt) **[Thêm]**. `4B 4D 41 53 56` ("KMASV") của nhóm **không phải RID đã đăng ký**, chỉ dùng để học.

**Tình huống: một công ty viết applet ví điện tử, bán cho trường A và trường B.**

| Câu hỏi | Trả lời |
|---|---|
| Có phải sửa mã, build lại cho mỗi trường? | **Không.** Cùng một CAP. Mỗi trường cài với **tham số** của mình (PIN quản trị, hạn mức, số ô nhớ) |
| Hai trường muốn AID theo hệ thống của họ? | Cài với **Instance AID** khác; applet gọi `register(bArray, bOffset+1, Li)` để nhận AID đó |
| Một thẻ cần **hai** ví (ví học phí, ví căng tin) từ cùng lớp applet? | Cài **hai thể hiện** với hai Instance AID khác nhau. Trường dữ liệu **không được `static`**, nếu không hai ví dùng chung (đề TH4 để `static` là sai chỗ này) |
| Muốn đổi AID hoặc cấu hình sau khi đã phát hành? | **Không đổi được**: AID gán một lần khi `register`. Phải **xóa thể hiện và cài lại** → dữ liệu của thể hiện cũ **mất**. Vì vậy chọn AID, cấu hình cẩn thận trước khi phát hành |
| Vì sao không viết cứng PIN quản trị vào mã? | Mọi thẻ của mọi trường có cùng PIN mà công ty viết applet biết. Đề tài từng có PIN mặc định `12345678` và đã bỏ (F-01) |
| Ai được cài applet lên thẻ thật? | Chủ thẻ phát hành (Issuer) qua Card Manager/Security Domain có khóa (GlobalPlatform) **[Thêm]**; JCIDE thì ai cũng cài được |

## 6. Áp vào đề tài: hàm tạo của `StudentCard`

[134–238](../../code/applet/src/sinhvien/StudentCard.java#L134). Tham số: `PIN quản trị` hoặc `PIN quản trị | 00 | PUK quản trị`.

| Bước | Dòng | Làm gì | Bài học TH4 áp vào |
|---|---|---|---|
| 0 | 142–178 | Nhảy qua `Li`+AID, nhảy qua `Lc`+thông tin điều khiển, đọc `La`; tìm byte `00`; kiểm PIN 4–16, PUK ≥ 12; sai → `6A 80` | **Kiểm tham số trước khi cấp phát**; không giả định `Lc = 0` |
| 1 | 181–216 | Tạo **mọi** mảng bền (≈ 8,8 KB), 3 `OwnerPIN`, `tmp`, 2 khóa phiên, bộ băm, 2 bộ mã AES, bộ ký RSA, bộ số ngẫu nhiên, `KeyPair` | **Tạo hết lúc cài**; ảnh 7 680 byte giữ chỗ sẵn |
| 2 | 218–227 | Salt ngẫu nhiên; băm PIN quản trị (và PUK quản trị) | Cá nhân hóa bằng tham số |
| 3 | 229 | `state = BLANK` | |
| 4 | 232–237 | `Li == 0` → `register()`; khác 0 → `register(bArray, bOffset+1, Li)` | **`register` cuối**; dùng Instance AID người cài đưa vào |

Tách hai pha "cài đặt" và "phát hành":

| Pha | Lúc nào | Đưa vào gì | Bằng gì |
|---|---|---|---|
| **Cài đặt** (TH4) | Một lần khi nạp applet | PIN quản trị của trường, (PUK quản trị) | Tham số `install` |
| **Phát hành** (đề tài) | Khi giao thẻ cho sinh viên | Mã SV, PIN, PUK sinh viên, cặp khóa RSA, thông tin | Lệnh `INIT_CARD 30` + `WRITE_OBJ` |

Lý do tách: tham số `install` chỉ có **một lần** và bị giới hạn độ dài (`bLength` là `byte`, ≤ 127); thông tin sinh viên dài, có ảnh, phải ghi sau qua APDU; cặp khóa RSA sinh trên thẻ lúc phát hành.

## 7. "Nếu… thì…"

| Nếu | Thì |
|---|---|
| Gọi `register` đầu hàm tạo, lỗi xảy ra sau | Applet đã đăng ký nhưng thiếu đối tượng → chạy là `6F 00` |
| Không gọi `register` | Cài thất bại, không chọn được |
| Gọi `register()` không tham số nhưng người cài đưa Instance AID khác | Đăng ký theo AID lớp; SELECT bằng Instance AID có thể lỗi (jCardSim không theo đặc tả ở điểm này, đừng demo trên giả lập) |
| Trường `static` | Hai thể hiện dùng chung dữ liệu |
| Quên điền tham số khi cài `StudentCard` trong JCIDE | Cài bị từ chối (`6A 80`) |
| Cài hai thể hiện trùng Instance AID | Bị từ chối (`SystemException.ILLEGAL_AID`) |
| Giữ `bArray` vào trường để dùng sau | Không được: mảng toàn cục |

## 8. Câu hỏi vấn đáp

**8 câu của cô (trả lời đầy đủ ở [TH4-cau-hoi-install.md](../../thuc-hanh/TH4-cau-hoi-install.md))**
1. `install` dùng làm gì? Tạo thể hiện applet; JCRE gọi ở bước cuối cài đặt; giống `main`.
2. Khởi tạo và đăng ký thế nào? `install` → `new` → hàm tạo; `register`.
3. ★ Đối tượng tạo lúc nào cũng được, sao nên tạo lúc khởi tạo? Mục 3.
4. Hàm tạo có tham số không, truyền gì? Có thể có: `bArray, bOffset, bLength` chứa `Li AID Lc … La dữ liệu`.
5. `register` để làm gì? Lưu tham chiếu applet vào JCRE và gán AID.
6. Mấy phương thức `register`? Hai: `register()` (AID mặc định) và `register(bArray, off, len)` (AID chỉ định).
7. ★ Vì sao sau này applet có AID khác giá trị ban đầu? AID trong CAP chỉ là mặc định; lúc cài người cài cấp Instance AID khác (mục 5).
8. Vì sao cần thay đổi trong quá trình hoạt động? Lúc chạy đổi **dữ liệu** qua APDU; AID và cấu hình đổi **lúc cài** để một CAP dùng nhiều nơi.

**Thêm**
9. ★ Công ty bán applet cho nhiều đơn vị thì cấu hình thế nào? Mục 5.
10. Muốn đổi AID sau khi đã phát hành? Xóa và cài lại, mất dữ liệu.
11. RID, PIX là gì? Mục 5.
12. Vì sao kiểm tham số trước khi cấp phát? Sai thì dừng sớm, không để lại gì.
13. Vì sao `register` đặt cuối? Lỗi trước đó thì JCRE dọn sạch.
14. ★ Đề tài đưa gì vào tham số cài đặt, vì sao không viết cứng? PIN quản trị (+ PUK quản trị); viết cứng thì mọi thẻ chung PIN (F-01).
15. Vì sao thông tin sinh viên không đưa vào tham số cài đặt? Một lần, ≤ 127 byte; thông tin dài, có ảnh; RSA sinh lúc phát hành.
16. Hai thể hiện cùng lớp có chung dữ liệu không? Trường thường: riêng; `static`: chung.
17. Đổi số môn thi (bài 4.5) sau khi cài? Không; cài lại với tham số mới.
