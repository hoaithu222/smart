# 03 · Luồng toàn hệ thống thẻ sinh viên: từ lúc cài applet tới lúc mất thẻ

> File này nhìn **cả vòng đời** của một thẻ và chỉ ra ở mỗi bước: ai làm, dữ liệu gì, nằm ở đâu, dùng công cụ mật mã nào, bảo vệ mục tiêu gì.
> Chi tiết tới byte và dòng mã: [bao-cao/luong.md](../bao-cao/luong.md). Kết quả chạy thật của các lệnh: [bao-cao/kich-ban/lan1-jcide.apdu](../bao-cao/kich-ban/lan1-jcide.apdu) (38/38 trên giả lập).

## 1. Các bên và ranh giới tin cậy

```text
 ┌──────────── VÙNG TIN CẬY CAO ────────────┐        ┌──────── VÙNG TIN CẬY TRUNG BÌNH ────────┐
 │ THẺ (chip, applet StudentCard)            │        │ MÁY TÍNH + PHẦN MỀM Swing                │
 │  khóa bí mật RSA, DEK, băm PIN, số dư     │◀─APDU─▶│  thấy dữ liệu RÕ khi đọc/ghi             │
 │  tự quyết: PIN đúng? đủ tiền? ký?         │  PC/SC │  sinh challenge, nonce; kiểm chữ ký      │
 └───────────────────────────────────────────┘ (rõ)   └───────────────┬──────────────────────────┘
                                                                        │ JDBC
                                                       ┌────────────────▼─────────────────────────┐
                                                       │ CSDL SQL Server: hồ sơ, KHÓA CÔNG KHAI,   │
                                                       │ biên nhận đã kiểm chữ ký, tài khoản cán bộ│
                                                       │ = GỐC TIN CẬY cho việc nhận diện thẻ thật │
                                                       └──────────────────────────────────────────┘
 Con người: sinh viên (biết PIN, PUK) · phòng Đào tạo (biết PIN quản trị) · thu ngân · giảng viên
```

Nguyên tắc phân vai của đề tài: **thẻ quyết định** (PIN đúng/sai, đủ tiền, ký hay không); **máy tính hiển thị và ghi sổ** (CSDL chỉ nhận biên nhận đã kiểm chữ ký).

## 2. Vòng đời một thẻ

```text
[0] Build applet ──▶ [1] Cài applet (tham số: PIN quản trị) ──▶ thẻ BLANK
──▶ [2] Phát hành: mã SV, PIN, PUK, sinh RSA, ghi thông tin ──▶ thẻ ACTIVE
──▶ [3] Dùng hằng ngày: cắm thẻ (xác thực RSA) · nhập PIN · xem/sửa thông tin · nạp/trả · điểm danh
──▶ [4] Sự cố: quên PIN → PUK · sai PUK 5 lần → LOCKED · mất thẻ → báo mất / khóa · phát hành lại
──▶ [5] Đối soát thẻ ↔ CSDL
```

![Hình 3. Máy trạng thái của thẻ và của PIN](hinh/h03-vong-doi-the.svg)

*Hình 3. BLANK → ACTIVE ↔ LOCKED và vòng trạng thái của PIN. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-3-máy-trạng-thái-của-thẻ-và-của-pin).*

### Bước 1 – Cài applet

| | |
|---|---|
| Ai | Người quản lý thẻ (JCIDE: bấm Run với **Application Specific Parameters**) |
| Dữ liệu vào | Instance AID `4B4D4153560101`; PIN quản trị (`87654321`), có thể kèm `00` + PUK quản trị |
| Thẻ làm | Kiểm tham số → tạo **mọi** đối tượng (≈ 8,8 KB) → sinh salt → lưu **băm** PIN quản trị → `register` |
| Mật mã | SHA-256 (băm PIN quản trị), số ngẫu nhiên (salt) |
| Bảo vệ | Không có PIN quản trị mặc định ai cũng biết (F-01) |
| Bài thực hành | TH4 (`install`, tham số, AID), TH2 (`tmp` là `CLEAR_ON_RESET` vì dùng lúc cài) |

### Bước 2 – Phát hành (đăng ký)

| Bước con | Thẻ | CSDL | Mật mã / mục tiêu |
|---|---|---|---|
| Đăng nhập quản trị trên thẻ | `VERIFY_ADMIN` | | kiểm soát truy cập |
| Khởi tạo | `INIT_CARD`: lưu mã SV; DEK ngẫu nhiên, bọc bằng KEK(PIN), KEK(PUK); băm PIN, PUK; **sinh cặp RSA**; ACTIVE ghi **cuối** | | KDF, AES-ECB (bọc), băm, RSA; TH3 (thứ tự ghi an toàn) |
| Lấy khóa công khai | `GET_PUBKEY` | lưu `the` (mã SV, n, e, ACTIVE); thẻ cũ → REVOKED | phân phối khóa công khai |
| Lưu hồ sơ | | `sinh_vien` (kèm ảnh) | |
| Ghi thông tin lên thẻ | `VERIFY_PIN` mở DEK; `WRITE_OBJ` INFO, CONTACT, ảnh; thẻ **tự mã AES-CBC** | | bí mật dữ liệu lưu trên thẻ |
| Kiểm lại | `AUTH_CARD` | so với khóa vừa lưu | xác thực thực thể |
| Giao PUK cho sinh viên | | | khôi phục khi quên PIN |

![Hình 7. Đăng ký và xác thực](hinh/h07-dang-ky-xac-thuc.svg)

*Hình 7. Pha đăng ký (một lần) và pha xác thực (mỗi lần cắm thẻ). Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-7-đăng-ký-và-xác-thực-bằng-thử-thách--phản-hồi).*

![Hình 4. Cây khóa của thẻ](hinh/h04-cay-khoa-dek-kek.svg)

*Hình 4. Phát hành tạo ra cây khóa này: PIN/PUK → KEK → bọc DEK → DEK mã dữ liệu. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-4-cây-khóa-của-thẻ-pin--kek--dek--dữ-liệu).*

Đây là **thời điểm nhạy cảm nhất**: hệ thống tin khóa công khai đọc lúc này là của thẻ thật ([dang-ky-xac-thuc mục 2.2](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md#22-thời-điểm-đăng-ký-là-thời-điểm-nhạy-cảm-nhất)).

### Bước 3 – Dùng hằng ngày

| Việc | Luồng ngắn | Cần | Mục tiêu bảo vệ |
|---|---|---|---|
| **Cắm thẻ** | SELECT → `GET_STATUS` (thẻ xưng mã SV) → lấy khóa CSDL → challenge 16 byte → thẻ ký → kiểm | thẻ thật | xác thực thực thể, chống thẻ giả, chống phát lại |
| **Nhập PIN** | `VERIFY_PIN`: băm, so trong chip; sai giảm bộ đếm **trước**; đúng mở DEK vào RAM | PIN | kiểm soát truy cập, chống dò PIN |
| **Xem thông tin** | `READ_OBJ` từng khối: thẻ giải AES → máy tính bỏ đệm → TLV | phiên PIN | bí mật khi mất thẻ |
| **Sửa liên lạc** | `WRITE_OBJ 02` (sinh viên) | phiên PIN | |
| **Sửa học vụ / ảnh** | `VERIFY_ADMIN` + `WRITE_OBJ 01/03` | phiên PIN + PIN quản trị | phân quyền trên thẻ |
| **Đổi PIN** | `CHANGE_PIN`: kiểm PIN cũ, bọc lại DEK + băm PIN mới **trong một giao dịch** | PIN cũ | không mất dữ liệu, không lệch khi rút thẻ |
| **Nạp / thanh toán** | `TOPUP`/`PAY` có PIN trong lệnh → kiểm tiền → giao dịch {số dư, bộ đếm, nhật ký} → ký biên nhận → phần mềm kiểm chữ ký, bộ đếm → ghi CSDL | PIN mỗi lần | nguyên tử, toàn vẹn, nguồn gốc, chống chối bỏ, chống lặp |
| **Điểm danh** | `CHECK_IN` (không PIN) → ký biên nhận loại 03 → ghi CSDL | thẻ thật | chống điểm danh hộ (phải có thẻ thật) |
| **Rút thẻ** | JCRE xóa cờ PIN, khóa phiên (RAM) | | phiên tự kết thúc |

![Hình 8. Thẻ trừ tiền và rút thẻ giữa chừng](hinh/h08-giao-dich-tru-tien.svg)

*Hình 8. Lệnh PAY: kiểm hết rồi mới ghi, giao dịch nguyên tử, 5 thời điểm rút thẻ. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-8-thẻ-trừ-tiền-và-rút-thẻ-giữa-chừng).*

### Bước 4 – Sự cố

| Sự cố | Xử lý | Dữ liệu |
|---|---|---|
| Sai PIN 3 lần | PIN khóa (`69 83`); dùng PUK: `UNBLOCK_PIN` mở bản DEK bọc bằng PUK, bọc lại bằng PIN mới | **còn nguyên** |
| Sai PUK 5 lần | thẻ LOCKED; quản trị `SET_LOCK 00` (PUK về 5 lượt) | còn nguyên |
| Sai PIN quản trị 5 lần | `UNBLOCK_ADMIN` bằng PUK quản trị (nếu lúc cài có nạp) | còn nguyên |
| Mất thẻ | Báo mất trong CSDL (`LOCKED`): mọi máy từ chối; người nhặt không có PIN thì không đọc được thông tin | mã hóa trên thẻ |
| Thẻ hỏng / cấp lại | Cài lại applet → phát hành lại → khóa RSA mới, khóa cũ `REVOKED`; hồ sơ lấy từ `sinh_vien` | số dư cũ trên thẻ hỏng mất (CSDL có lịch sử để đối chiếu) |

### Bước 5 – Đối soát

Màn Ví đọc nhật ký 10 bản ghi trên thẻ, so bộ đếm với `bo_dem_cuoi` trong CSDL: khớp → "Khớp CSDL"; thẻ lớn hơn → "Thẻ có N giao dịch chưa ghi sổ" (thẻ đã trừ tiền nhưng phần mềm chưa nhận biên nhận, vd rút thẻ đúng lúc). Chỉ phát hiện, không tự ghi bù (F-08).

## 3. Dữ liệu nằm ở đâu, dạng gì

| Dữ liệu | Trên thẻ (EEPROM) | Trên thẻ (RAM) | Trên đường APDU | Trong phần mềm | Trong CSDL |
|---|---|---|---|---|---|
| PIN, PUK | **băm** có salt | cờ "đã xác thực" | **rõ** (trong lệnh) | rõ khi gõ, không lưu | không |
| Họ tên, quê quán, ảnh | **bản mã AES** | — | **rõ** (sau khi thẻ giải) | rõ khi hiển thị | **rõ** (`sinh_vien`) |
| Mã SV | **rõ** | | rõ | rõ | rõ |
| DEK | **đã bọc** (2 bản) | **rõ khi phiên mở** (khóa tạm) | không bao giờ | không | không |
| Khóa bí mật RSA | rõ trong đối tượng `KeyPair` (không lệnh nào đọc ra) | | không bao giờ | không | không |
| Khóa công khai RSA | có | | khi phát hành | | **có** (`the`) |
| Số dư | **rõ** (bền) | | trong biên nhận | | sổ đối soát |
| Biên nhận | nhật ký 12 byte (không ký) | | có chữ ký | kiểm chữ ký | **có chữ ký** (`giao_dich`) |

![Hình 10. Bộ nhớ bền và tạm của applet](hinh/h10-bo-nho-ben-tam.svg)

*Hình 10. Từng trường của `StudentCard` thuộc loại bộ nhớ nào và sự kiện nào xóa nó. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-10-dữ-liệu-của-applet-nằm-ở-đâu-sống-tới-khi-nào).*

Hai điểm hay bị hỏi:

1. **Đường APDU không mã hóa**: PIN và thông tin rõ đi qua đầu đọc. Đề tài bảo vệ **dữ liệu lưu trên thẻ** (khi mất thẻ), không bảo vệ đường truyền. Hướng mở rộng: kênh bảo mật với khóa phiên bọc bằng khóa công khai của thẻ ([th6 mục 4.5](../bao-cao/thuc-hanh/th6-mat-ma.md#45-gửi-dữ-liệu-bí-mật-cho-một-người-bằng-mật-mã-khóa-công-khai-slide-8)).
2. **CSDL có thông tin rõ**: CSDL nằm ở máy chủ có phân quyền; mã hóa trên thẻ là để người nhặt được thẻ không đọc được.

## 4. Mỗi bài thực hành nằm ở đâu trong luồng

| Bài | Xuất hiện ở bước | Vai trò |
|---|---|---|
| TH1 APDU | mọi bước | mọi tương tác là một lệnh APDU |
| TH2 bền / tạm | 1, 3 | băm PIN, số dư bền; phiên PIN, DEK tạm |
| TH3 giao dịch | 2, 3, 4 | nạp/trả, đổi PIN, mở PUK; `state` ghi cuối khi phát hành |
| TH4 install | 1 | PIN quản trị qua tham số, tạo hết đối tượng, `register` cuối |
| TH5 chia sẻ | (không dùng) | lý do chọn một applet; hướng mở rộng applet thư viện |
| TH6 mật mã | 1–5 | băm, KDF, AES, RSA, chữ ký, thử thách – phản hồi |
| APDU mở rộng | (không dùng) | lý do chia khối 240 byte |
| Kết nối | mọi bước | PC/SC, `javax.smartcardio` |

## 5. Tự kiểm tra

1. Kể 6 bước vòng đời một thẻ, mỗi bước dùng công cụ mật mã nào.
2. Vì sao phát hành là thời điểm nhạy cảm nhất?
3. Dữ liệu nào **không bao giờ** đi qua đường APDU?
4. Mất thẻ thì người nhặt được làm được gì, không làm được gì?
5. Quên PIN, sai PUK, sai PIN quản trị: mỗi trường hợp dữ liệu có mất không?
6. Vì sao CSDL có thông tin rõ mà vẫn phải mã hóa trên thẻ?
