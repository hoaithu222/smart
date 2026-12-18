# 02 – Dữ liệu: cái gì ở thẻ, cái gì ở CSDL (như thẻ CCCD)

> Tính năng này trả lời yêu cầu **R4** của cô (tóm tắt từ ghi chú tay và buổi học 16/12/2026): xử lý được ảnh; lưu dữ liệu vào thẻ **và** vào CSDL *giống thẻ căn cước gắn chip* (thẻ giữ thông tin chung, CSDL giữ thêm thông tin khác, khóa công khai và dữ liệu quản lý).
> Đọc xong thư mục này bạn phải nói được: (1) mỗi trường dữ liệu nằm ở thẻ, ở CSDL hay cả hai, và **vì sao**; (2) trên thẻ dữ liệu được đóng gói và mã hóa thế nào (TLV, đệm, khối 240 byte, IV); (3) CSDL có những bảng nào, nối với nhau ra sao; (4) lúc phát hành dữ liệu đi đường nào; (5) nếu cô bắt **thêm một trường mới** (lên thẻ, hoặc chỉ ở CSDL) thì sửa những chỗ nào.

Mục lục: [0. Tóm tắt](#0-tóm-tắt-1-phút) · [1. Cô yêu cầu gì](#1-cô-yêu-cầu-gì--mình-làm-gì) · [2. Thẻ CCCD](#2-ý-tưởng-giống-thẻ-căn-cước-gắn-chip) · [3. Bản đồ dữ liệu](#3-bản-đồ-dữ-liệu-từng-trường-nằm-ở-đâu) · [4. Bộ nhớ trên thẻ](#4-bộ-nhớ-trên-thẻ) · [5. TLV, đệm, khối, IV](#5-từ-chữ-thành-byte-tlv-đệm-khối-240-iv) · [6. CSDL](#6-csdl-năm-bảng) · [7. Phát hành](#7-lúc-phát-hành-dữ-liệu-đi-đường-nào) · [8. Ảnh](#8-ảnh-đi-hai-đường-mã-hóa-hai-kiểu) · [9. Riêng tư](#9-vì-sao-cccd-và-thường-trú-không-xuống-thẻ) · [10. SQL mẫu](#10-câu-sql-mẫu-chạy-cả-sqlite-lẫn-sql-server) · [11. Tự nâng cấp](#11-csdl-cũ-tự-nâng-cấp) · [12. Cô bắt sửa](#12-cô-bắt-sửa-code-ngay-tại-chỗ) · [13. Demo](#13-kịch-bản-demo-3-phút) · [14. Bẫy](#14-bẫy-khi-demo--khi-bị-hỏi) · [15. Tự kiểm tra](#15-tự-kiểm-tra) · [16. Bản đồ code](#16-bản-đồ-code)

---

## 0. Tóm tắt 1 phút

- **Thẻ giữ phần mang theo người**: họ tên, ngày sinh, lớp…, quê quán, SĐT, email, ảnh 120×160 và ví tiền. Tất cả nằm trong bộ nhớ EEPROM của chip, đã **mã hóa AES-128-CBC** bằng khóa DEK (khóa DEK chỉ mở được bằng PIN).
- **CSDL giữ phần quản lý**: có thêm **số CCCD, địa chỉ thường trú** (không bao giờ xuống thẻ), khóa công khai RSA của thẻ, số thẻ, nonce khôi phục, chế độ PIN, người phát hành, trạng thái, toàn bộ sổ giao dịch, và tài khoản đăng nhập.
- **Ba vùng, không lẫn lộn**: chỉ ở thẻ (bí mật: PIN băm, 3 bản DEK bọc, khóa bí mật RSA) · cả hai (hồ sơ, ảnh, số thẻ) · chỉ ở CSDL (CCCD, thường trú, metadata). Hình 2 là bản đồ chính.
- **Dung lượng thẻ rất nhỏ**: `INFO` 480 byte, `CONTACT` 240 byte, `PHOTO` 7 680 byte. Cộng các mảng EEPROM trong applet được **8 760 byte**, riêng ảnh chiếm 87,7%.
- **Hai tay phải khớp nhau**: chỉ **một** chỗ quyết định trường nào xuống thẻ (hai mảng `INFO_TAGS`, `CONTACT_TAGS` trong `CardIssuer`). Trường không nằm trong hai mảng đó thì không có đường xuống thẻ.

---

## 1. Cô yêu cầu gì? → Mình làm gì

| Cô yêu cầu (R4) | Mình làm |
|---|---|
| Xử lý được ảnh | Ảnh chuyển về JPEG 120×160, ≤ 7 600 byte (`ImageUtil`, `app.photo.*`); `PhotoCheck` kiểm chữ ký byte JPEG, kích thước, dấu kết thúc `FF D9` (xem [../06-validate-anh/README.md](../06-validate-anh/README.md)) |
| Lưu vào thẻ | Ba đối tượng mã hóa AES: `INFO` 480 · `CONTACT` 240 · `PHOTO` 7 680 byte |
| Lưu vào CSDL "giống CCCD" | Bảng `sinh_vien` (hồ sơ đầy đủ + **CCCD + thường trú**), bảng `the` (khóa công khai + metadata), bảng `giao_dich` (sổ biên nhận) |
| Thẻ giữ thông tin chung, CSDL giữ thêm | Hai cột `so_cccd`, `dia_chi_thuong_tru` chỉ ở CSDL; xuất danh sách không có hai cột đó |
| Ảnh trong CSDL cũng phải an toàn | Ảnh lưu dạng `"SBC1" ‖ IV ‖ AES-GCM(ảnh)`, AAD = mã SV (mục 8) |
| (Kiểm chứng được) | `FeatureTest`, mục "Trường chỉ lưu CSDL (CCCD, thường trú) và ảnh mã hóa trong CSDL": kiểm CCCD không lọt xuống thẻ, sửa thẻ không làm mất CCCD, ảnh DB là `SBC1`, xuất danh sách không có CCCD (cả bộ: 126/126 trên SQLite, 127/127 trên SQL Server) |

R2 (kiểm tra dữ liệu nhập) có thư mục riêng; ở đây chỉ nhắc `ProfileValidator` vì nó quyết định trường nào được đi tiếp vào CSDL (mục 12).

---

## 2. Ý tưởng: giống thẻ căn cước gắn chip

**Kể bằng chuyện đời thường.** Thẻ CCCD gắn chip chỉ mang **thông tin chung** của công dân và dữ liệu để chứng minh chip là thật. Hồ sơ quản lý đầy đủ hơn nằm ở **cơ sở dữ liệu của cơ quan cấp**; hai bên gặp nhau ở **số định danh cá nhân**. Mất thẻ thì cơ quan cấp lại, hồ sơ vẫn còn. Cơ quan sửa hồ sơ thì không cần công dân cầm thẻ tới.

![Giống thẻ CCCD gắn chip](hinh/h01-cccd-va-the-sinh-vien.svg)

| Thẻ CCCD gắn chip | Thẻ sinh viên Smart Card | Vì sao làm vậy |
|---|---|---|
| Chip giữ thông tin chung | `INFO` + `CONTACT` + `PHOTO` trong EEPROM, mã hóa AES | Đưa thẻ cho máy đọc là biết người này là ai, không cần mạng |
| Số định danh cá nhân 12 số | Mã SV (ví dụ `CT070254`) và số thẻ `KMA-yyyyMMdd-NNNNNN` | Hai bên cùng tra bằng số này; mã SV nằm rõ trên thẻ, đọc không cần PIN |
| Hồ sơ đầy đủ ở cơ quan cấp | CSDL: `sinh_vien` có thêm CCCD, thường trú | Thông tin nhạy cảm không cần mang theo người |
| Khóa để chứng minh chip thật | Khóa **công khai** RSA ở CSDL, khóa **bí mật** ở lại trong chip | Máy gửi thử thách, thẻ ký, máy kiểm bằng khóa công khai trong CSDL |
| Cơ quan cấp lại khi mất | Thẻ cũ → `REVOKED`, thẻ mới là dòng mới trong bảng `the` | Mất thẻ không mất hồ sơ |
| Chip rất nhỏ | EEPROM thẻ: ô ảnh 7 680 byte | Bắt buộc nén ảnh và để dành chỗ cho trường quan trọng |

**Điều cần nhớ:** CSDL *không* phải bản sao của thẻ. Thẻ có thứ CSDL không có (PIN băm, DEK bọc, khóa bí mật RSA), CSDL có thứ thẻ không có (CCCD, thường trú, lịch sử người phát hành…).

---

## 3. Bản đồ dữ liệu: từng trường nằm ở đâu

![Bản đồ dữ liệu ba vùng](hinh/h02-ban-do-du-lieu.svg)

### 3.1. Hồ sơ sinh viên

| Trường | Trên thẻ | Trong CSDL (`sinh_vien`) | Ghi chú |
|---|---|---|---|
| Mã sinh viên | `cardId` (≤ 16 byte, **rõ**) và `INFO` tag `01` | `ma_sv` (PK) | Chỉ `[A-Za-z0-9]{1,16}`; là mối nối giữa thẻ và CSDL |
| Họ tên | `INFO` tag `02` | `ho_ten` (100, `NOT NULL`) | |
| Ngày sinh | `INFO` tag `03` | `ngay_sinh` (10) | Dạng `dd/MM/yyyy` |
| Giới tính | `INFO` tag `04` | `gioi_tinh` (5) | Chỉ `Nam` hoặc `Nữ` |
| Lớp | `INFO` tag `05` | `lop` (20) | |
| Khoa / ngành | `INFO` tag `06` | `khoa_nganh` (100) | |
| Khóa học | `INFO` tag `07` | `khoa_hoc` (30) | |
| Hạn thẻ | `INFO` tag `08` | `han_the` (10) | |
| Quê quán | `CONTACT` tag `11` | `que_quan` (200) | Sinh viên tự sửa được (chỉ cần PIN) |
| Số điện thoại | `CONTACT` tag `12` | `sdt` (15) | |
| Email | `CONTACT` tag `13` | `email` (100) | |
| Ảnh chân dung | `PHOTO` (JPEG thô, **không có tag**) | `anh` (AES-GCM, tiền tố `SBC1`) | Mục 8 |
| **Số CCCD** | **không có** | `so_cccd` (12) | Chỉ ở CSDL |
| **Địa chỉ thường trú** | **không có** | `dia_chi_thuong_tru` (200) | Chỉ ở CSDL |
| Ngày tạo hồ sơ | không | `ngay_tao` | Chỉ để quản lý |

### 3.2. Thẻ, khóa và ví (bảng `the`, `giao_dich`)

| Dữ liệu | Trên thẻ | Trong CSDL (`the`) | Ghi chú |
|---|---|---|---|
| Số thẻ | `cardNo` (≤ 24 byte, rõ) | `so_the` (24, UNIQUE) | `KMA-yyyyMMdd-NNNNNN` = 19 ký tự; **khác mã SV** |
| Khóa công khai RSA-1024 | thẻ tự sinh lúc `INIT_CARD` | `rsa_modulus`, `rsa_exponent` | Lấy lên bằng `GET_PUBKEY` rồi lưu |
| Khóa bí mật RSA | **chỉ trong chip** | – | Không có lệnh nào đọc ra |
| Vân tay khóa | – | `van_tay_khoa` (64 hex) | `SHA-256(modulus)`, để đối chiếu nhanh |
| Số vòng PBKDF2 | `kdfIter` (2 byte) | `kdf_iter` | Mặc định 1000, tối đa 10000 |
| Trạng thái | `state`: trắng / hoạt động / khóa | `trang_thai`: `ACTIVE`, `LOCKED`, **`REVOKED`** | `REVOKED` chỉ có ở CSDL (thẻ cũ đã bị thay) |
| Lý do khóa | – | `ly_do_khoa` | Báo mất ghi ở đây |
| PIN, PUK, PIN quản trị | **băm** trong `OwnerPIN` | – | CSDL không có cột nào chứa PIN |
| 3 bản DEK bọc, `escCheck` | trong EEPROM | – | Xem [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) |
| Nonce khôi phục | – | `escrow_nonce` (16 hex) | Không bí mật; để máy trường tính lại khóa khôi phục |
| Chế độ PIN ban đầu | – | `che_do_pin`: `DEFAULT` / `RANDOM` / `OWN` | |
| Người phát hành | – | `nguoi_phat_hanh` | Tên đăng nhập của admin |
| Ngày phát hành · ngày kích hoạt | – | `ngay_phat_hanh` · `ngay_kich_hoat` | `ngay_kich_hoat = NULL` nghĩa là chưa đổi PIN lần đầu |
| Số dư (ví) | `balance` (2 byte, tối đa 30 000 nghìn đồng) | **không có cột số dư**; lấy từ `giao_dich.so_du_sau` của biên nhận gần nhất | `listStudents` tính bằng truy vấn con |
| Bộ đếm giao dịch | `txCounter` | `the.bo_dem_cuoi`, `giao_dich.bo_dem` | Thẻ mới chạy lại từ 0 |
| Nhật ký ví | **10** biên nhận gần nhất (`log`, mỗi cái 12 byte) | **mọi** biên nhận + chữ ký RSA `chu_ky` | Thẻ nhỏ nên chỉ giữ 10 |

> Quy tắc nhớ: **cái gì cần mang theo người và đọc khi không có mạng → thẻ; cái gì để quản lý, tra cứu, đối chiếu hoặc riêng tư → CSDL; cái gì là bí mật → chỉ chip (hoặc chỉ file `escrow.key`).**

---

## 4. Bộ nhớ trên thẻ

Thẻ không có "ổ đĩa"; nó có **EEPROM** (còn lại sau khi rút điện) và **RAM** (mất khi rút thẻ). Applet `StudentCard` xin cấp hết mảng EEPROM **một lần lúc cài đặt** (hàm tạo, dòng ~260–274), nên dung lượng không đổi theo dữ liệu.

![Bộ nhớ trên thẻ](hinh/h03-bo-nho-tren-the.svg)

| Nhóm | Mảng (`StudentCard.java`) | Kích thước | Ghi chú |
|---|---|---:|---|
| Ba ô dữ liệu | `infoData` · `contactData` · `photoData` | 480 · 240 · **7 680** byte | `INFO_MAX`, `CONTACT_MAX`, `PHOTO_MAX` (dòng 92–94) |
| Định danh | `cardId` 16 · `cardNo` 24 | 40 | Đọc được không cần PIN |
| Khóa và bí mật | `adminPukHash` 32 · `salt` 16 · `dekByPin/Puk/Esc` 3 × 16 · `escCheck` 32 | 128 | Thẻ **không** lưu PIN hay KEK |
| Quản lý ô dữ liệu | `objLen` 4 × 2 · `objIv` 4 × 16 | 72 | Độ dài đã đệm + IV gốc của từng ô |
| Nhật ký ví | `log` = 10 × 12 | 120 | `LOG_SIZE`, `LOG_REC` |
| **Tổng các mảng** | | **8 760** | 87,7% là ảnh |
| Ngoài tổng trên | 3 × `OwnerPIN` (băm ≤ 32 byte + bộ đếm) · cặp khóa RSA-1024 · vài biến (`state`, `balance`, `txCounter`, `kdfIter`, cờ…) | – | RSA khoảng 0,45 KB là **ước tính**, tùy thẻ |
| RAM | `tmp` 240 · `kdf` 256 (xóa khi reset) · khóa AES `dek`, `kek` 16 (xóa khi bỏ chọn) | ~528 | Mất khi rút thẻ |

**Hai điều hay bị hỏi:**

1. *Vì sao ảnh nhỏ thế (120×160, ≤ 7 600 byte)?* Vì ô ảnh chỉ 7 680 byte. `app.photo.maxBytes` mặc định 7 600, tức để dư 80 byte so với ô (phần đệm chỉ cần tối đa 16 byte). Ảnh lớn hơn bị phần mềm nén lại hoặc từ chối trước khi chạm vào thẻ (`CardIssuer.validate`).
2. *Con số 9 324 byte của file CAP là gì?* Đó là **mã chương trình** của applet, khác hẳn dung lượng dữ liệu ở bảng trên.

**Thẻ lộ gì khi không có PIN?** Lệnh `GET_STATUS` (INS `0x10`) không đòi PIN và trả: trạng thái, số lần thử PIN/PUK còn lại, vài cờ, **độ dài đã đệm** của ba ô, **mã SV, số thẻ**, số vòng PBKDF2. Người nhặt được thẻ biết mã SV và số thẻ, nhưng **không** thấy tên, ngày sinh, ảnh. Đó là chủ ý: máy quét phải biết thẻ của ai để tra CSDL.

Sơ đồ chi tiết về khóa nằm ở [../../kien-thuc/hinh/h04-cay-khoa-dek-kek.svg](../../kien-thuc/hinh/h04-cay-khoa-dek-kek.svg), bộ nhớ bên trong thẻ ở [../../kien-thuc/hinh/h10-bo-nho-ben-tam.svg](../../kien-thuc/hinh/h10-bo-nho-ben-tam.svg).

---

## 5. Từ chữ thành byte: TLV, đệm, khối 240, IV

Thẻ **không hiểu** "họ tên" hay "ngày sinh". Nó chỉ giữ một dải byte đã mã hóa. Máy tính tự đóng gói các trường thành dải byte theo kiểu **TLV** (`ProfileTlv.encode`): `[tag 1 byte][len 1 byte][giá trị UTF-8]`.

![TLV từng byte](hinh/h04-tlv-tung-byte.svg)

### 5.1. Bảng tag

| Nhóm tag | Tên trong `ProfileTlv` | Ô nhớ | Xuống thẻ? |
|---|---|---|---|
| `0x01`–`0x08` | `MA_SV`, `HO_TEN`, `NGAY_SINH`, `GIOI_TINH`, `LOP`, `KHOA_NGANH`, `KHOA_HOC`, `HAN_THE` | `INFO` | Có |
| `0x11`–`0x13` | `QUE_QUAN`, `SDT`, `EMAIL` | `CONTACT` | Có |
| `0x21`, `0x22` | `CCCD`, `THUONG_TRU` (mảng `DB_ONLY_TAGS`) | – | **Không** |

Quy ước nhóm: `0x01–0x0F` học vụ (INFO), `0x11–0x1F` liên lạc (CONTACT), `0x21–0x2F` chỉ CSDL. Tag `0x21`, `0x22` dùng chung kiểu `Map<Integer,String>` với các tag trên để cả hồ sơ đi qua một đường, nhưng **không có đường nào đưa chúng vào hai mảng tag của thẻ**.

### 5.2. Ví dụ: hồ sơ của `CT070254` từng byte

Lấy dữ liệu mẫu `Điền dữ liệu mẫu` của màn "Phát hành thẻ": Vũ Thị Hoài Thu, 09/10/2002, Nữ, `CT7C`, "Công nghệ thông tin", "CT7 (2022–2027)", hạn thẻ 30/06/2027.

| Tag | Giá trị | Số chữ | Số byte UTF-8 | Cả trường (+2) |
|---|---|---:|---:|---:|
| `01` | `CT070254` | 8 | 8 | 10 |
| `02` | `Vũ Thị Hoài Thu` | 15 | **19** | 21 |
| `03` | `09/10/2002` | 10 | 10 | 12 |
| `04` | `Nữ` | 2 | **4** | 6 |
| `05` | `CT7C` | 4 | 4 | 6 |
| `06` | `Công nghệ thông tin` | 19 | **23** | 25 |
| `07` | `CT7 (2022–2027)` | 15 | **17** | 19 |
| `08` | `30/06/2027` | 10 | 10 | 12 |
| | | | **Cộng** | **111** |

Chữ có dấu tốn 2 byte (`ũ` = `C5 A9`, `à` = `C3 A0`, `ô` = `C3 B4`), 3 byte (`ị` = `E1 BB 8B`, `ữ` = `E1 BB AF`, `ệ` = `E1 BB 87`), dấu gạch ngang dài `–` cũng 3 byte (`E2 80 93`). **`len` đếm byte, không đếm chữ.** Dải 111 byte đó, sau khi đệm, là:

```
01 08 43 54 30 37 30 32 35 34 02 13 56 c5 a9 20     <- 01 MA_SV, rồi 02 HO_TEN (len 0x13 = 19)
54 68 e1 bb 8b 20 48 6f c3 a0 69 20 54 68 75 03     <- ... "Thị Hoài Thu", rồi 03 NGAY_SINH
0a 30 39 2f 31 30 2f 32 30 30 32 04 04 4e e1 bb     <- "09/10/2002", rồi 04 GIOI_TINH (len 4)
af 05 04 43 54 37 43 06 17 43 c3 b4 6e 67 20 6e     <- "Nữ", 05 LOP "CT7C", 06 KHOA_NGANH (len 0x17 = 23)
67 68 e1 bb 87 20 74 68 c3 b4 6e 67 20 74 69 6e
07 11 43 54 37 20 28 32 30 32 32 e2 80 93 32 30     <- 07 KHOA_HOC (len 0x11 = 17)
32 37 29 08 0a 33 30 2f 30 36 2f 32 30 32 37 80     <- 08 HAN_THE, rồi byte đệm 80
```

Các hàng trên được tính bằng chương trình nhỏ trên Node (cùng quy tắc với `ProfileTlv.encode` và `CardCrypto.pad`), không phải đo từ thẻ thật. `CONTACT` của cùng sinh viên: quê quán 35 byte + SĐT 10 + email 19, cộng tiêu đề (3 × 2) = **70 byte**, đệm lên **80**.

### 5.3. Đệm ISO/IEC 9797-1 phương pháp 2

AES làm việc theo **khối 16 byte**, nên dải byte phải dài bội của 16. Quy tắc (`CardCrypto.pad`): thêm một byte `0x80`, rồi thêm `0x00` cho đủ bội 16. **Luôn thêm ít nhất 1 byte**, kể cả khi dữ liệu đã tròn khối.

| Độ dài TLV | Sau đệm | Ghi chú |
|---:|---:|---|
| 111 (`INFO` của CT070254) | 112 | Thêm đúng 1 byte `80`: khối cuối = 15 byte dữ liệu + `80` |
| 70 (`CONTACT` của CT070254) | 80 | `80` rồi 9 byte `00` |
| 112 | **128** | Tròn khối vẫn thêm nguyên một khối đệm |
| 479 | 480 | **Dài nhất** `INFO` còn vừa |
| 480 | 496 | Vượt ô `INFO` → bị từ chối |

Khi đọc, máy tính tìm byte `0x80` **cuối cùng** rồi cắt (`CardCrypto.unpad`). Vì vậy `INFO` tối đa **479 byte TLV**, `CONTACT` tối đa **239**, `PHOTO` tối đa **7 679** (cấu hình mặc định chặn ở 7 600).

### 5.4. Chia khối 240 byte và IV

- Một lệnh APDU chỉ mang được ít dữ liệu, nên máy chia dải đã đệm thành **khối (chunk) 240 byte = 15 khối AES** (`CardClient.writeObject`, hằng `CHUNK = 240`). `INFO` 480 byte = tối đa 2 chunk, `CONTACT` = 1, `PHOTO` = tối đa 32.
- Mỗi lệnh ghi (INS `0x40`) mang `P1` = mã ô (1 `INFO`, 2 `CONTACT`, 3 `PHOTO`), `P2` = số thứ tự chunk, dữ liệu là **bản rõ đã đệm** (≤ 240 byte, bội của 16). **Thẻ tự mã hóa** bằng AES-128-CBC với DEK rồi mới ghi vào EEPROM; đọc (INS `0x41`) thì thẻ giải mã rồi trả bản rõ cho máy (cần phiên PIN).
- **IV**: lúc ghi chunk 0, thẻ sinh **IV gốc 16 byte ngẫu nhiên** cho ô đó (lưu ở `objIv`). IV của chunk `k` = IV gốc với **byte cuối XOR `k`** (`makeIv`). Ví dụ IV gốc có byte cuối `AF`, chunk 5 → `AF ⊕ 05 = AA`. Mỗi chunk vì thế mã hóa độc lập, IV mỗi chunk khác nhau, nhưng thẻ chỉ cần nhớ một IV gốc cho mỗi ô.
- Chunk sau phải **nối tiếp** chunk trước (`off == objLen`), không thì thẻ từ chối `6B00`; ghi chunk 0 là ghi lại từ đầu (đặt `objLen = 0`).
- Ai ghi được gì (tầng thẻ): `CONTACT` chỉ cần phiên PIN sinh viên; `INFO` và `PHOTO` cần **thêm PIN quản trị** (`requireAdmin`). Đó là lý do sinh viên tự sửa được quê quán nhưng không tự sửa được tên.

> **Tại sao CBC mà không có MAC?** Thẻ không có tag kiểm toàn vẹn cho `INFO`/`PHOTO` (điểm yếu F-13 đã thừa nhận). Ảnh trong CSDL thì dùng GCM nên có kiểm toàn vẹn (mục 8).

---

## 6. CSDL: năm bảng

Phần mềm chạy được với **SQLite** (chạy thử, chạy test) và **SQL Server** (bản demo thật). Hai file `schema-sqlite.sql`, `schema-sqlserver.sql` cùng bảng, cùng cột; `DatabaseBootstrap.open` tự chọn file theo tên sản phẩm CSDL.

![Sơ đồ quan hệ CSDL](hinh/h05-so-do-quan-he-csdl.svg)

| Bảng | Số cột | Khóa | Dùng để |
|---|---:|---|---|
| `sinh_vien` | 15 | PK `ma_sv` | Hồ sơ: 10 cột trùng với thẻ + `anh` + 2 cột chỉ CSDL + `ngay_tao` |
| `the` | 15 | PK `id`; FK `ma_sv` → `sinh_vien`; UNIQUE (lọc) `so_the` | Mỗi lần phát hành một dòng: khóa công khai, số thẻ, metadata |
| `giao_dich` | 12 | PK `id`; FK `ma_sv`, FK `the_id`; UNIQUE `(the_id, bo_dem)` | Biên nhận nạp / chi / điểm danh, kèm chữ ký RSA |
| `nguoi_dung` | 5 | PK `ten_dang_nhap` | Tài khoản `admin`, `thungan`, `gv` (băm SHA-256 + salt) |
| `phong` | 2 | PK `ma_phong` | Danh sách phòng cho điểm danh (515 · 769 · 1025) |

**Vì sao một sinh viên có nhiều dòng `the`?** Mất thẻ, hỏng thẻ, cấp lại: mỗi lần là một thẻ vật lý mới với cặp khóa RSA mới. `CardRepository.saveIssuedCard` chuyển các thẻ cũ của sinh viên đó sang `REVOKED` rồi thêm dòng `ACTIVE` mới **trong cùng một giao dịch** (hoặc đổi hết, hoặc không đổi gì).

**Vì sao `giao_dich` gắn `the_id` chứ không chỉ `ma_sv`?** Bộ đếm `bo_dem` là của **từng thẻ**: thẻ mới chạy lại từ 0. Nếu ràng buộc là `(ma_sv, bo_dem)` thì thẻ mới sẽ đụng biên nhận của thẻ cũ. Vì vậy ràng buộc là `(the_id, bo_dem)`.

**Vì sao `so_the` dùng chỉ mục lọc?** Thẻ cũ (trước khi có số thẻ) để `so_the = NULL`. Trên SQL Server, `UNIQUE` thường chỉ cho **một** `NULL`, nên chỉ mục được tạo kiểu `WHERE so_the IS NOT NULL`. SQLite cho phép nhiều `NULL` nên chỉ mục thường là đủ. Chỉ mục này cũng là **chốt chống trùng thật**: hai máy cùng cấp số thẻ một lúc thì máy ghi sau bị `SQLException` và giao dịch hoàn tác (`nextCardNo` chỉ *đề xuất* số).

---

## 7. Lúc phát hành: dữ liệu đi đường nào

![Luồng phát hành](hinh/h06-luong-phat-hanh-the.svg)

**Màn "Phát hành thẻ" (từng thẻ)** – `IssueCardPage.issueOnCard`:

1. Thẻ phải **trắng** (`status().state == 0`), rồi `VERIFY_ADMIN` bằng PIN quản trị thẻ.
2. `upsertStudent`: ghi **cả hồ sơ** (kể cả CCCD, thường trú, ảnh đã mã hóa) vào `sinh_vien` — *trước khi đụng tới thẻ*.
3. `nextCardNo` + tính khóa khôi phục `RK` từ khóa trường (khóa trường là file `escrow.key`, không ở thẻ, không ở CSDL).
4. `INIT_CARD`: thẻ ghi `cardId`, số thẻ, sinh `salt`, DEK, bọc DEK ba lần, **tự sinh cặp RSA**.
5. `verifyPin` rồi `writeObject` ba lần: `INFO`, `CONTACT`, `PHOTO` (thẻ mã hóa).
6. Lấy từ thẻ lên: khóa **công khai** (`publicKeyParts`) và `kdfIter`.
7. `saveIssuedCard`: thêm dòng `the` (khóa công khai, số thẻ, nonce, vòng KDF, chế độ PIN, người phát hành, vân tay) **sau cùng**; thẻ cũ → `REVOKED`.
8. `session.refresh()`: gửi thử thách, thẻ ký, máy kiểm bằng khóa **lấy từ CSDL**; không đạt thì báo lỗi.

| | Phát hành lẻ (`IssueCardPage`) | Cấp hàng loạt (`CardIssuer.issue`, dùng bởi `BatchIssuePage`) |
|---|---|---|
| Hồ sơ | Nhập trên form, **ghi vào `sinh_vien` ở bước 2** | Đã có sẵn trong CSDL; `CardIssuer.load` **chỉ đọc**, không ghi đè |
| Trường nào xuống thẻ | Hai hàm `infoFields()` và `contactFields()` | Hai mảng `INFO_TAGS`, `CONTACT_TAGS` (qua `load`) |
| Kiểm chữ ký RSA | **Sau** khi ghi sổ, bằng khóa từ CSDL | **Trước** khi ghi sổ, bằng khóa vừa lấy từ thẻ |
| Lỗi giữa chừng | Hồ sơ đã nằm trong CSDL; thẻ bị ghi dở thì phải bỏ | CSDL **không đổi**; `IssueException.cardTouched` báo thẻ có phải bỏ không |
| Ghi bảng `the` | Sau cùng | Sau cùng |

**Sau khi phát hành, sửa dữ liệu thì ghi ở đâu trước?** Hai thao tác sửa trên màn "Thông tin thẻ" đều ghi **thẻ trước, CSDL sau**:

| Việc | Ghi thẻ | Ghi CSDL | Ai làm được |
|---|---|---|---|
| Sinh viên sửa quê quán / SĐT / email (`MyInfoPage.saveContact`) | `writeObject(CONTACT)` | `updateContact` | Sinh viên (PIN), admin |
| Admin sửa học vụ / ảnh (`MyInfoPage.saveInfo`) | `VERIFY_ADMIN`, `writeObject(INFO)` (+ `PHOTO`) | `upsertStudent` (không có CCCD → `COALESCE` giữ nguyên) | Chỉ admin |
| Admin đổi CCCD / thường trú | không đụng tới thẻ | `upsertStudent` khi **phát hành lại** (nút "Lấy từ CSDL (phát hành lại)", sửa ô CCCD rồi phát hành); ngoài đường đó chỉ còn sửa bằng SQL | Admin (màn "Thông tin thẻ" chỉ **hiển thị** hai ô này, không cho sửa) |

---

## 8. Ảnh: đi hai đường, mã hóa hai kiểu

Cô yêu cầu "xử lý được ảnh". Bức ảnh gốc (JPEG/PNG, tới 8 MB) được `ImageUtil` đổi thành **một** JPEG 120×160 giảm chất lượng đến khi ≤ `app.photo.maxBytes` (7 600). **Cùng đúng những byte đó** đi hai đường:

| | Trên thẻ | Trong CSDL |
|---|---|---|
| Cột / ô | `PHOTO` (7 680 byte) | `sinh_vien.anh` |
| Dạng lưu | JPEG thô **đệm** rồi **AES-128-CBC** bằng DEK, chunk 240 | `"SBC1"` ‖ IV (12 byte) ‖ ciphertext ‖ tag (16 byte) |
| Thuật toán | AES-CBC (không MAC) | **AES-128-GCM** (có tag toàn vẹn) |
| Khóa | DEK trong thẻ (mở bằng PIN) | `HMAC-SHA256(khóa trường, "PHOTO1")[0..16]` |
| Ràng buộc người | – | **AAD = mã SV**: gắn bản mã sang hàng sinh viên khác thì giải mã lỗi |
| Ai đọc | Phiên PIN sinh viên | Phần mềm có file `escrow.key` |

Những điều `FeatureTest` đã kiểm: ảnh trong CSDL có tiền tố `SBC1` và khác ảnh gốc; mã hóa hai lần cho bản mã khác nhau (IV ngẫu nhiên); sửa 1 bit bị phát hiện; đổi mã SV hoặc đổi khóa trường thì giải mã thất bại. Ảnh lưu kiểu cũ (chưa mã hóa) vẫn đọc được: `decryptPhoto` thấy không có tiền tố `SBC1` thì trả nguyên.

**Mất `escrow.key` thì sao?** Mất khả năng cấp lại PIN bằng khóa khôi phục **và** mất khả năng giải mã ảnh trong CSDL. Thẻ vẫn dùng bình thường (ảnh trên thẻ giải mã bằng DEK). Vì vậy file này phải **sao lưu riêng**. Dòng trong file có dạng `SBC-SCHOOL-KEY-V1 <64 hex>` (32 byte); mọi khóa khôi phục là `RK = HMAC(khóa trường, "ESC1|" ‖ số thẻ ‖ "|" ‖ nonce)[0..16]`, nonce 8 byte ngẫu nhiên (16 hex) lưu ở `the.escrow_nonce`.

---

## 9. Vì sao CCCD và thường trú không xuống thẻ

Có **sáu lớp** cùng giữ nguyên tắc "trường chỉ-CSDL không bao giờ ra khỏi CSDL". Nhớ thứ tự này để trả lời khi cô hỏi "làm sao đảm bảo".

| # | Lớp | Ở đâu | Tác dụng |
|---|---|---|---|
| 1 | **Danh sách trắng** | `CardIssuer.INFO_TAGS`, `CONTACT_TAGS`; hàm `load` chỉ chép đúng các tag đó | Tag lạ (kể cả `0x21`, `0x22`) không bao giờ vào hồ sơ ghi thẻ |
| 2 | Form phát hành | `IssueCardPage.infoFields/contactFields` không có CCCD; CCCD đi qua biến `dbOnly` riêng | Hai đường tách bạch ngay từ lúc nhập |
| 3 | Kiểm dung lượng | `StudentForm.validate` bỏ qua hai tag này khi cộng dung lượng thẻ | Không bắt người dùng "nén" thứ không xuống thẻ |
| 4 | `COALESCE` | `CardRepository.upsertStudent`: `so_cccd = COALESCE(?, so_cccd)` | Màn "sửa thông tin thẻ" không có CCCD nên **không xóa** CCCD trong CSDL |
| 5 | Xuất file | `Exports.STUDENT_HEADER` / `PROFILE_COLUMNS` không có CCCD, thường trú, PIN | Danh sách gửi đi không lộ dữ liệu nhạy cảm |
| 6 | Giao diện | Khung "Thông tin chỉ lưu trong CSDL" của `MyInfoPage` chỉ hiện với admin (`ctx.isAdmin()`) | Sinh viên đọc thẻ của mình không thấy CCCD |

Kiểm tự động: `FeatureTest` có 5 câu liên quan (CSDL giữ CCCD và thường trú; hồ sơ ghi thẻ không chứa chúng; hai tag nằm ngoài `info`/`contact`; sửa thẻ không làm mất CCCD; file xuất không chứa CCCD).

**Nói thẳng những giới hạn** (cô thích nghe trung thực):

- Trong CSDL, **chỉ cột `anh` được mã hóa**. `so_cccd`, họ tên… là chữ thường. Ai lấy được file CSDL là đọc được CCCD. Giảm nhẹ: phân quyền file/thư mục, mã hóa ổ đĩa, hoặc mã hóa cột (hướng mở rộng).
- Không thể **xóa** CCCD bằng cách để trống ô: `put()` bỏ qua ô trống và `COALESCE` giữ giá trị cũ. Muốn xóa phải sửa trực tiếp bằng SQL.
- Thẻ và CSDL **có thể lệch** nếu ai đó sửa CSDL bằng tay (thẻ không biết). Khi cô hỏi "bên nào đúng": thẻ đúng với thứ nằm trên thẻ, CSDL đúng với thứ quản lý; muốn đồng bộ phải ghi lại bằng màn "Thông tin thẻ" hoặc phát hành lại.
- `GET_STATUS` công khai mã SV và số thẻ (mục 4).

---

## 10. Câu SQL mẫu chạy cả SQLite lẫn SQL Server

Nguyên tắc code của nhóm: **chỉ dùng phần SQL chung** để một câu chạy được trên cả hai CSDL. Cụ thể `CardRepository` không dùng `LIMIT`, `TOP`, `MERGE`, `INSERT OR REPLACE` (giới hạn số dòng bằng `setMaxRows` của JDBC); "lấy dòng mới nhất" bằng truy vấn con `MAX(id)`; "thêm hoặc cập nhật" bằng `UPDATE` trước rồi `INSERT` nếu không có dòng nào bị đổi.

Các câu dưới đây đã chạy thử trên SQLite với dữ liệu mẫu (CT070254 có 2 thẻ, FT0001 một thẻ, FT0002 chưa có thẻ). Với SQL Server, cú pháp đều là phần chung của T-SQL; **riêng câu kiểm kích thước ảnh phải đổi hàm** (bảng cuối).

| # | Mục đích | Câu SQL | Kết quả mẫu |
|---|---|---|---|
| 1 | Sinh viên + thẻ mới nhất | `SELECT s.ma_sv, s.ho_ten, t.so_the, t.trang_thai FROM sinh_vien s JOIN the t ON t.ma_sv = s.ma_sv WHERE t.id = (SELECT MAX(t2.id) FROM the t2 WHERE t2.ma_sv = s.ma_sv) ORDER BY s.ma_sv` | CT070254 → `KMA-20261218-000001` `ACTIVE`; FT0001 → `…000002` |
| 2 | Sinh viên **chưa có thẻ** | `SELECT s.ma_sv, s.ho_ten FROM sinh_vien s WHERE NOT EXISTS (SELECT 1 FROM the t WHERE t.ma_sv = s.ma_sv)` | FT0002 |
| 3 | Mỗi sinh viên đã được cấp mấy thẻ | `SELECT ma_sv, COUNT(*) AS da_cap, SUM(CASE WHEN trang_thai = 'ACTIVE' THEN 1 ELSE 0 END) AS dang_dung FROM the GROUP BY ma_sv` | CT070254: 2 thẻ, 1 đang dùng |
| 4 | Thẻ **chưa kích hoạt** (chưa đổi PIN lần đầu) | `SELECT ma_sv, so_the FROM the WHERE trang_thai = 'ACTIVE' AND ngay_kich_hoat IS NULL` | CT070254 / `…000001` |
| 5 | Số thẻ bị trùng (phải ra rỗng) | `SELECT so_the, COUNT(*) AS n FROM the WHERE so_the IS NOT NULL GROUP BY so_the HAVING COUNT(*) > 1` | (rỗng) |
| 6 | Số thẻ lớn nhất trong ngày | `SELECT MAX(so_the) FROM the WHERE so_the LIKE 'KMA-20261218-%'` | `KMA-20261218-000002` |
| 7 | Thiếu số CCCD | `SELECT ma_sv FROM sinh_vien WHERE so_cccd IS NULL OR so_cccd = ''` | FT0002 |
| 8 | Số dư theo biên nhận cuối của thẻ mới nhất | `SELECT g.so_du_sau FROM giao_dich g WHERE g.the_id = (SELECT MAX(id) FROM the WHERE ma_sv = 'CT070254') AND g.loai <> 'CHECKIN' AND g.bo_dem = (SELECT MAX(g2.bo_dem) FROM giao_dich g2 WHERE g2.the_id = g.the_id AND g2.loai <> 'CHECKIN')` | 85 |
| 9 | Kiểm chỉ mục UNIQUE của số thẻ | Thử `INSERT` hai thẻ cùng `so_the`; rồi `INSERT` hai thẻ đều `so_the = NULL` | Lần đầu **lỗi** `UNIQUE constraint failed: the.so_the`; lần sau **được** (SQL Server cũng được nhờ chỉ mục lọc) |

**Chỗ khác nhau giữa hai CSDL** (nên biết nếu cô bảo viết câu mới):

| Việc | SQLite | SQL Server |
|---|---|---|
| Kích thước ảnh | `SELECT ma_sv, length(anh) FROM sinh_vien` | `SELECT ma_sv, DATALENGTH(anh) FROM sinh_vien` (SQLite báo `no such function: DATALENGTH`) |
| 4 byte đầu của ảnh (kiểm `SBC1`) | `hex(substr(anh, 1, 4))` → `53424331` | `CONVERT(VARCHAR(8), SUBSTRING(anh, 1, 4), 2)` |
| Cắt chuỗi | `SUBSTRING(x, 1, 16)` dùng được (SQLite JDBC 3.41 ≥ 3.34), `substr` cũng được | `SUBSTRING` |
| Tự tăng khóa | `INTEGER PRIMARY KEY AUTOINCREMENT` | `INT IDENTITY(1,1)` |
| Giờ hiện tại làm mặc định | `CURRENT_TIMESTAMP` | `SYSDATETIME()` |
| So sánh chữ hoa/thường | `=` phân biệt hoa/thường | mặc định **không** phân biệt; vì vậy `studentExists` dùng `UPPER(ma_sv) = UPPER(?)` để hai bên cho cùng kết quả |
| Chuỗi tiếng Việt | `'…'` | `N'…'` |

Các câu cho SQL Server chưa được chạy riêng trong đợt viết tài liệu này; cả phần mềm thì đã được kiểm trên SQL Server thật bằng `code\run-test-sqlserver.cmd` (database riêng `the_sinh_vien_test`, tự xóa sau khi chạy).

---

## 11. CSDL cũ tự nâng cấp

Cô đòi thêm cột thì CSDL đã có dữ liệu phải **không mất gì** và không bắt người dùng chạy tay. Phần mềm tự làm mỗi lần khởi động (`DatabaseBootstrap.open`):

| | SQL Server | SQLite |
|---|---|---|
| Cách làm | File `schema-sqlserver.sql` tự chạy; mỗi cột mới có khối `IF COL_LENGTH(N'dbo.the', N'so_the') IS NULL ALTER TABLE dbo.the ADD so_the NVARCHAR(24) NULL;` | `CREATE TABLE IF NOT EXISTS` không thêm cột; hàm `upgradeSqlite` đọc `PRAGMA table_info(<bảng>)` và `ALTER TABLE … ADD COLUMN` cho cột còn thiếu |
| Cột được nâng cấp | `sinh_vien`: `so_cccd`, `dia_chi_thuong_tru`, `ngay_tao` · `the`: `so_the`, `escrow_nonce`, `kdf_iter`, `che_do_pin`, `nguoi_phat_hanh`, `ngay_kich_hoat`, `van_tay_khoa` | Cùng danh sách (mảng `add` ở dòng 89–94) |
| Chỉ mục số thẻ | `CREATE UNIQUE INDEX uq_the_so_the … WHERE so_the IS NOT NULL` | `CREATE UNIQUE INDEX IF NOT EXISTS uq_the_so_the ON the (so_the)` |
| `giao_dich` cũ (chưa có `the_id`) | `ALTER … ADD the_id`, gán biên nhận cũ về thẻ phát hành trước thời điểm ghi, rồi đổi ràng buộc | Đổi tên bảng → tạo bảng mới → chép sang (`giao_dich_cu`) → xóa bảng tạm |
| Chạy lại nhiều lần | Không hỏng (mọi câu đều có kiểm tra tồn tại) | Không hỏng (chỉ thêm cột chưa có) |

**Sự thật cần nói:** cột mới thêm bằng `ALTER` đều cho phép `NULL` (dữ liệu cũ nhận `NULL`); `ngay_tao` thêm bằng `ALTER` **không có** giá trị mặc định giờ hiện tại (khác với bảng tạo mới). Về kiểm thử: `LedgerTest` tạo hẳn một CSDL kiểu cũ (thiếu cả các cột mới lẫn `the_id`) rồi mở bằng `DatabaseBootstrap.open`, nên nếu nâng cấp cột lỗi thì `open` ném lỗi và test hỏng; nhưng test **chỉ khẳng định** về bảng `giao_dich`, chưa có câu kiểm riêng "cột `so_cccd` đã có sau nâng cấp". Việc nâng cấp các cột mới được kiểm tay trên cả hai CSDL.

**Bẫy khi sửa file `.sql`:** `CardRepository.runScript` bỏ các dòng bắt đầu bằng `--` rồi **tách câu theo dấu `;`**. Vì vậy **đừng đặt dấu `;` bên trong chú thích cuối dòng hay trong chuỗi**; mỗi câu kết thúc bằng đúng một dấu `;`.

---

## 12. Cô bắt sửa code ngay tại chỗ

### 12.1. Thêm trường "Dân tộc" lên thẻ (ô `INFO`, tag `0x09`)

Một trường lên thẻ phải sửa **cả đường xuống thẻ và đường lưu CSDL**, vì thẻ và CSDL cùng giữ nó.

| # | File | Sửa gì |
|---|---|---|
| 1 | `host/ProfileTlv.java` (~dòng 22) | `public static final int DAN_TOC = 0x09;` (nhóm INFO `0x01–0x0F`) |
| 2 | `host/ProfileValidator.java` (~dòng 152) | `text(r, raw, ProfileTlv.DAN_TOC, "Dân tộc", 30);` — không bắt buộc, tối đa 30 ký tự |
| 3 | `host/CardIssuer.java` (dòng 26–27) | Thêm `ProfileTlv.DAN_TOC` vào `INFO_TAGS`. **Đây là chỗ quyết định "xuống thẻ"**; `validate` đã tự kiểm dung lượng |
| 4 | `host/CardRepository.java` — `upsertStudent` (171–175) | Thêm `"dan_toc"` vào `cols` **và** `DAN_TOC` vào `tags` cùng vị trí; câu `INSERT` (dòng ~206) có 14 dấu `?` → **15** |
| 5 | `host/CardRepository.java` — `findStudent` (253–264) | Thêm `dan_toc` vào `SELECT` **và** tag vào mảng `tags` đúng thứ tự cột |
| 6 | `host/db/schema-sqlite.sql`, `schema-sqlserver.sql` | Cột `dan_toc` trong `CREATE TABLE sinh_vien`; SQL Server thêm khối `IF COL_LENGTH(N'dbo.sinh_vien', N'dan_toc') IS NULL ALTER TABLE dbo.sinh_vien ADD dan_toc NVARCHAR(30) NULL;` |
| 7 | `host/DatabaseBootstrap.java` — `upgradeSqlite` (89–94) | Thêm `{"sinh_vien", "dan_toc", "VARCHAR(30)"}` vào mảng `add` |
| 8 | `ui/IssueCardPage.java` (ô ~52, form ~77, `fillSample` ~179, `loadFromDb` ~209, `infoFields` ~272) | Thêm ô nhập và đưa vào `infoFields()` |
| 9 | `ui/StudentForm.java` (ô ~39, form ~55, `fields()` ~105) | Thêm ô nhập và `put(m, ProfileTlv.DAN_TOC, …)` |
| 10 | `ui/MyInfoPage.java` (`infoTags` 35–36, nhãn 38, bố cục ~65) | Thêm tag và nhãn để màn "Thông tin thẻ" hiện và sửa được |
| 11 | `host/Exports.java` (dòng 21–27) | Nếu muốn xuất: thêm **cả** `STUDENT_HEADER` **và** `PROFILE_COLUMNS` cùng vị trí (hai mảng song song) |
| 12 | `test/src/FeatureTest.java` — `student(...)` (85–100) | Thêm dữ liệu mẫu; thêm câu kiểm "Dân tộc có trong `INFO` TLV"; chạy `code\run-feature-test.cmd` |

**Không phải sửa:** applet. Ô `INFO` 480 byte đủ: thêm `09 04 4B 69 6E 68` (`Dân tộc: Kinh` mất 6 byte) thì `INFO` thành 117 byte, đệm lên **128**. Mỗi trường mới tốn `2 + số byte UTF-8` (chữ có dấu tốn 2–3 byte); còn dư 479 − 111 = **368 byte**. Thẻ cũ không có tag `0x09`: `ProfileTlv.decode` không từ chối tag lạ hay thiếu, chỉ trả bản đồ không có khóa đó; muốn ghi lên thẻ cũ, dùng "Sửa thông tin học vụ" (admin).

### 12.2. Thêm "Email phụ huynh" chỉ ở CSDL (tag `0x23`)

Trường **chỉ ở CSDL** thì làm ít việc hơn ở phía thẻ, nhưng có hai chỗ rất dễ quên.

| # | File | Sửa gì |
|---|---|---|
| 1 | `host/ProfileTlv.java` | `EMAIL_PHU_HUYNH = 0x23;` và thêm vào `DB_ONLY_TAGS` **theo cùng thứ tự với `dbCols`** (ở bước 3) |
| 2 | `host/ProfileValidator.java` (sau dòng 197) | Kiểm bằng `isEmail(...)` như đoạn email (dòng 178–185). **Phải có**: `StudentForm` chỉ lưu giá trị mà `ProfileValidator` trả về, trường không được nhắc tới sẽ rơi âm thầm |
| 3 | `host/CardRepository.java` — `upsertStudent` | `dbCols = {"so_cccd", "dia_chi_thuong_tru", "email_phu_huynh"}`; câu `INSERT` 14 → **15** dấu `?`. `COALESCE` đã tự có |
| 4 | `host/CardRepository.java` — `findStudent` | Thêm cột vào `SELECT` và tag vào mảng `tags` |
| 5 | Hai file schema + `upgradeSqlite` | Như 12.1 (cột `email_phu_huynh`) |
| 6 | `ui/StudentForm.java` — `validate` (dòng 134) | `if (tag == CCCD \|\| tag == THUONG_TRU) continue;` phải **thêm tag mới** (hoặc đổi thành vòng lặp trên `DB_ONLY_TAGS`). Quên thì vì `0x23 >= QUE_QUAN` nên trường bị tính nhầm vào dung lượng `CONTACT` |
| 7 | `ui/IssueCardPage.java` (`allFields` 321–326, `doIssue` 381–382) và `StudentForm.fields()` | Thêm ô nhập; đưa vào `allFields()` để kiểm và vào `dbOnly` để ghi |
| 8 | `ui/MyInfoPage.java` (khung `dbCard`, dòng 90–94 và 184–185) | Hiện ở khung "Thông tin chỉ lưu trong CSDL" (chỉ admin) |
| 9 | Test | Mở rộng `dbOnlyAndPhotoEncryption` (FeatureTest dòng 465–518): hồ sơ ghi thẻ không chứa; sửa thẻ không làm mất (COALESCE); file xuất không chứa |

**KHÔNG làm:** không thêm vào `INFO_TAGS`/`CONTACT_TAGS` (sẽ xuống thẻ), không thêm vào `Exports`.

### 12.3. Cô hỏi: "muốn ô INFO rộng hơn thì sao?"

Dung lượng là **hằng số lúc cài applet**: `INFO_MAX` (`StudentCard.java` dòng 92) và `CardIssuer.INFO_CAPACITY` (dòng 20) phải **bằng nhau**. Đổi xong phải build lại file CAP và **cài lại applet**; thẻ đã phát hành giữ ô cũ (EEPROM cấp một lần lúc cài). Kích thước ô nên là bội của 16 (khối AES). Tổng EEPROM của thẻ thật có hạn nên mỗi byte tăng ở `INFO` là một byte bớt đi ở chỗ khác.

---

## 13. Kịch bản demo 3 phút

Mục tiêu: để cô **thấy** "thẻ giữ ít, CSDL giữ thêm".

1. Đăng nhập `admin` → "Phát hành thẻ" → bấm **Điền dữ liệu mẫu** (CT070254). Chỉ vào dòng mô tả của khung: *"Phần chung ghi lên thẻ (TLV, thẻ mã hóa AES-128); CCCD và thường trú chỉ lưu CSDL"* và hai ô có nhãn **"(DB)"**.
2. Phát hành: đọc to bảy dòng tiến trình trên màn hình (Hình 6 tách chi tiết hơn: tám bước). Nói: "Hồ sơ vào CSDL trước, thẻ ghi sau, sổ thẻ ghi sau cùng."
3. Vào "Thông tin thẻ" → "Đọc thẻ" (nhập PIN): các khung INFO, CONTACT và ảnh là thứ **đọc từ thẻ**; khung **"Thông tin chỉ lưu trong CSDL"** hiện CCCD, thường trú. Hỏi cô: "Rút thẻ ra thì thông tin này còn ở đâu?" → Còn ở CSDL.
4. Đổi sang chế độ **Sinh viên** (nút ở hộp đăng nhập), đọc thẻ lần nữa: **khung CSDL biến mất** (chỉ `isAdmin()` mới hiện).
5. "Sinh viên & thẻ" → bấm **Xuất file thông tin (CSV)** → mở file: không có cột CCCD hay thường trú.
6. Mở CSDL (SQLite viewer hoặc SSMS): `SELECT ma_sv, so_cccd FROM sinh_vien` thấy CCCD; `SELECT length(anh) FROM sinh_vien` (SQL Server: `DATALENGTH`) và 4 byte đầu `SBC1` cho thấy ảnh đã mã hóa.

---

## 14. Bẫy khi demo / khi bị hỏi

1. **"Thẻ có lưu CCCD không?"** → Không. Nhưng thẻ *có* lưu mã SV và số thẻ ở dạng rõ (`GET_STATUS` không cần PIN). Đừng nói "thẻ không lưu gì rõ".
2. **Số thẻ ≠ mã SV.** `KMA-20261218-000001` là số thẻ vật lý (đổi khi cấp lại); `CT070254` là mã sinh viên (giữ nguyên).
3. **Màn "Thông tin thẻ" chỉ hiển thị CCCD, không sửa được.** Màn "Sinh viên & thẻ" chỉ có nút *thêm* hồ sơ mới, không có nút sửa hồ sơ (`insertStudent` không bao giờ đè hồ sơ cũ). Đường sửa CCCD qua giao diện duy nhất là phát hành lại; nhờ `COALESCE`, mọi màn khác không vô tình ghi đè hai ô này.
4. **Chỉ mã hóa ảnh trong CSDL, các cột khác thì không.** Đừng nói "CSDL được mã hóa".
5. **Đếm chữ ≠ đếm byte.** "Vũ Thị Hoài Thu" có 15 chữ nhưng 19 byte; `len` trong TLV là 19. Tính dung lượng phải theo byte.
6. **Thẻ mới → số dư 0.** `INIT_CARD` đặt `balance = 0`, `txCounter = 0`; sổ `giao_dich` của thẻ cũ vẫn ở CSDL nhưng không tự chuyển sang thẻ mới.

---

## 15. Tự kiểm tra

Gập tài liệu, tự trả lời rồi mới xem cột đáp án.

| # | Câu hỏi | Đáp án ngắn |
|---|---|---|
| 1 | Kể tên ba vùng dữ liệu, mỗi vùng một ví dụ | Chỉ thẻ: khóa bí mật RSA, PIN băm. Cả hai: họ tên, ảnh, số thẻ. Chỉ CSDL: số CCCD, thường trú, `van_tay_khoa` |
| 2 | Ba ô dữ liệu trên thẻ lớn bao nhiêu, vì sao ảnh phải nhỏ? | `INFO` 480, `CONTACT` 240, `PHOTO` 7 680 byte (tổng mảng EEPROM 8 760). Ô ảnh cố định lúc cài applet nên ảnh phải ≤ 7 600 byte |
| 3 | `INFO` có tag `01` `CT070254` (8 byte) và tag `04` "Nữ" (4 byte). TLV dài bao nhiêu, sau đệm bao nhiêu? | (2 + 8) + (2 + 4) = 16 byte; đệm luôn thêm ≥ 1 byte nên thành **32** |
| 4 | Vì sao `giao_dich` có UNIQUE `(the_id, bo_dem)` mà không phải `(ma_sv, bo_dem)`? | Bộ đếm là của từng thẻ; thẻ mới chạy lại từ 0 |
| 5 | Làm sao chắc CCCD không lọt xuống thẻ? | `INFO_TAGS`/`CONTACT_TAGS` là danh sách trắng, `load` chỉ chép tag trong đó; có test `FeatureTest` |
| 6 | Sửa thông tin thẻ có xóa CCCD trong CSDL không? | Không: `upsertStudent` dùng `so_cccd = COALESCE(?, so_cccd)` |

---

## 16. Bản đồ code

Số dòng theo bản code ngày 18/12/2026; nếu lệch vài dòng thì tìm theo tên hàm.

| Việc | File (dưới `code/…`) | Hàm / vị trí |
|---|---|---|
| Kích thước ô nhớ trên thẻ | `applet/src/sinhvien/StudentCard.java` | Hằng `INFO_MAX`, `CONTACT_MAX`, `PHOTO_MAX`, `CHUNK` (88–94); cấp phát mảng trong hàm tạo (260–274) |
| Ghi / đọc ô dữ liệu trên thẻ | cùng file | `writeObj` (753), `readObj` (788), `makeIv` (1082), `storage` (1087) |
| Trạng thái không cần PIN | cùng file | `getStatus` (395) |
| Số dư 0 khi phát hành | cùng file | `initCard` (603), `balance = 0` (682) |
| Đóng gói TLV, tag | `host/src/sinhvien/host/ProfileTlv.java` | Hằng tag (15–33), `encode` (38), `decode` (52) |
| Đệm / bỏ đệm | `host/CardCrypto.java` | `pad` (20), `unpad` (27) |
| Chia chunk 240 | `host/CardClient.java` | `writeObject` (237), `readObject` (246) |
| Trường nào xuống thẻ; dung lượng | `host/CardIssuer.java` | `INFO_CAPACITY`… (20–22), `INFO_TAGS`/`CONTACT_TAGS` (26–28), `load` (75), `validate` (103), `issue` (210) |
| Ghi hồ sơ, COALESCE | `host/CardRepository.java` | `upsertStudent` (168), `findStudent` (252), `findPhoto` (277), `saveIssuedCard` (351), `nextCardNo` (436), `markActivated` (461), `runScript` (118) |
| Ảnh trong CSDL | `host/SchoolKey.java` | `encryptPhoto` (118), `decryptPhoto` (140), `escrowKey` (92), `photoKey` (96); số thẻ: `CardNumber.format` (30) |
| Giới hạn ảnh | `host/PhotoCheck.java`, `host/AppConfig.java`, `ui/ImageUtil.java` | `verifyCardJpeg` (95); `app.photo.maxBytes/width/height` (155–163); `ImageUtil` (28) |
| Kiểm dữ liệu trước khi lưu | `host/ProfileValidator.java` | `validate` (99); trường chỉ CSDL (187–197); `text` (325) |
| Tạo bảng, nâng cấp | `host/DatabaseBootstrap.java` | `open` (26), `upgradeSqlite` (88) |
| Lược đồ | `host/src/sinhvien/host/db/schema-sqlite.sql`, `schema-sqlserver.sql` | Bảng `sinh_vien`, `the`, `giao_dich`, `nguoi_dung`, `phong` |
| Xuất file không có CCCD | `host/Exports.java` | `STUDENT_HEADER` (21), `PROFILE_COLUMNS` (25) |
| Phát hành lẻ | `ui/IssueCardPage.java` | `infoFields` (264), `contactFields` (277), `allFields` (321), `doIssue` (329), `issueOnCard` (427) |
| Sửa thông tin sau phát hành | `ui/MyInfoPage.java` | `saveContact` (199), `saveInfo` (234); khung chỉ-CSDL (90–100, 113–115) |
| Form thêm sinh viên | `ui/StudentForm.java` | `fields` (97), `validate` (125, vòng lặp bỏ tag chỉ-CSDL ở 134) |
| Kiểm thử | `test/src/FeatureTest.java` | `dbOnlyAndPhotoEncryption` (465–518); `LedgerTest` mục 2 (185–250) |

Link liên quan: [../01-phan-quyen/README.md](../01-phan-quyen/README.md) (ai được sửa trường nào) · [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) (DEK, KEK, PBKDF2) · [../../03-thiet-ke.md](../../03-thiet-ke.md) (thiết kế chung).
