# 03 · Thiết kế: thẻ, APDU, bảo mật, CSDL, phần mềm

> Khớp từng byte với mã mẫu [code/applet/src/sinhvien/StudentCard.java](code/applet/src/sinhvien/StudentCard.java) và [code/host/src/sinhvien/host/](code/host/src/sinhvien/host/). Sửa thiết kế thì sửa cả hai và chạy lại bộ test ([code/README.md](code/README.md)).
> **Cập nhật 18/12/2026** (theo yêu cầu buổi học 16/12): PBKDF2 thay SHA-256 đơn, khóa khôi phục (escrow), PIN mặc định + bắt đổi lần đầu (SW `6986`), số thẻ có quy tắc, validate dữ liệu/ảnh, ma trận phân quyền, ảnh trong CSDL mã hóa. Giải thích chi tiết từng tính năng (kèm hình) ở thư mục [cuoi-ky/](cuoi-ky/README.md); file này là **bảng tra byte**.
> Phiên bản API: **Java Card 2.2.2** (bộ chuyển đổi Feitian trong JCIDE, theo [huong-dan-ket-noi.md](../huong-dan-ket-noi.md)).

## 1. Kiến trúc tổng thể

```text
┌──────────────── Thẻ (Java Card 2.2.2) ────────────────┐
│ Applet StudentCard  AID 4B 4D 41 53 56 01 01           │
│  EEPROM: mã SV, số thẻ, PBKDF2(PIN/PUK/QT), 3 bản DEK   │
│          bọc (PIN/PUK/escrow), RSA, INFO/CONTACT/PHOTO  │
│          (AES), số dư, nhật ký vòng                      │
│  RAM   : tmp 240 B, kdf 256 B, khóa phiên DEK, cờ PIN   │
└───────────────▲───────────────────────────────────────┘
                │ APDU (CLA B0) qua PC/SC, T=0
                │ JCIDE: "JAVACOS Virtual Contact Reader 0"
┌───────────────┴──────── Máy tính (Java 8, NetBeans) ───┐
│  Giao diện Swing (4 nhóm màn hình theo vai trò)         │
│        │ gọi hàm, không tự ghép byte                    │
│  CardClient ── ApduChannel ─┬─ PcscChannel (thật)       │
│        │                    └─ kênh jCardSim (test)     │
│  CardRepository ── JDBC ── SQL Server (test: SQLite)    │
│  AppConfig ← app.properties                              │
└─────────────────────────────────────────────────────────┘
```

Nguyên tắc phân vai: **thẻ quyết định** (PIN đúng/sai, đủ tiền không, ký hay không); **máy tính hiển thị và ghi sổ** (CSDL chỉ nhận biên nhận đã kiểm chữ ký).

## 2. Bộ nhớ trên thẻ

### 2.1 Đối tượng bền (EEPROM) – cấp phát hết trong hàm tạo (TH4)

| Trường | Kiểu / cỡ | Ý nghĩa |
|---|---|---|
| `state` | byte | `00` BLANK · `01` ACTIVE · `02` LOCKED |
| `cardId`, `cardIdLen` | byte[16] | Mã sinh viên, **lưu rõ** (in trên mặt thẻ, cần để tra khóa công khai) |
| `cardNo`, `cardNoLen` | byte[24] | **Số thẻ có quy tắc** `KMA-yyyyMMdd-NNNNNN` (19 ký tự), máy tính sinh và gửi xuống lúc `INIT_CARD` |
| `salt` | byte[16] | Ngẫu nhiên, sinh lúc cài applet; PBKDF2 dùng `salt ‖ byte vai trò` |
| `kdfIter` | short | Số vòng PBKDF2 (mặc định 1000, tối đa 10000), cố định lúc cài applet |
| `pin`, `puk`, `admin` | `OwnerPIN` (3 / 5 / 5 lần, 32 byte) | Chứa **giá trị đối chiếu** `H('P'‖DK)` (DK = PBKDF2 của PIN), không chứa PIN |
| `adminPukHash`, `adminPukSet` | byte[32], boolean | Giá trị đối chiếu PUK quản trị (nếu lúc cài có nạp). **Không có bộ đếm sai** (F-02, mục 5.6) |
| `dekByPin`, `dekByPuk`, `dekByEsc` | byte[16] ×3 | DEK đã mã (AES-ECB) bằng KEK(PIN), KEK(PUK) và **khóa khôi phục RK** |
| `escCheck`, `escrowSet` | byte[32], boolean | `H('E'‖RK)` để thẻ kiểm RK gửi xuống mà **không giữ RK**; cờ "thẻ có escrow" |
| `pinMustChange` | boolean | PIN đang là PIN ban đầu/PIN tạm → chặn chức năng bằng `6986` tới khi đổi PIN (mục 5.1) |
| `rsaPair` | `KeyPair` RSA-1024 (CRT nếu có) | Sinh trên thẻ lúc phát hành |
| `infoData` / `contactData` / `photoData` | 480 / 240 / 7680 byte | Bản mã AES-CBC |
| `objLen` | short[4] | Độ dài (đã đệm) từng đối tượng |
| `objIv` | byte[64] | IV gốc từng đối tượng |
| `balance`, `txCounter` | short | Số dư (nghìn đồng), bộ đếm giao dịch |
| `log`, `logHead`, `logCount` | byte[120] | Nhật ký vòng 10 × 12 byte |

Tổng dữ liệu ≈ 8,9 KB + khóa RSA + mã applet → vừa thẻ JCOP 40 KB. Không có ảnh thì chỉ ≈ 1 KB.

### 2.2 Đối tượng tạm (RAM)

| Trường | Loại | Vì sao |
|---|---|---|
| `tmp` byte[240] | `CLEAR_ON_RESET` | Vùng làm việc: đầu vào băm, khóa trung gian, IV, dữ liệu cần ký. Không dùng `CLEAR_ON_DESELECT` vì hàm tạo cần dùng `tmp` để băm PIN quản trị **trong lúc cài đặt** – khi đó applet chưa được chọn, truy cập mảng `CLEAR_ON_DESELECT` sẽ lỗi. Dữ liệu nhạy cảm được xóa tay ngay sau khi dùng |
| `kdf` byte[256] | `CLEAR_ON_RESET` | Vùng làm việc riêng của PBKDF2/HMAC (miếng đệm ipad/opad, `U`, `T`); xóa ngay sau khi tính xong `DK` |
| `dek`, `kek` | `AESKey` `TYPE_AES_TRANSIENT_DESELECT` | Khóa dữ liệu chỉ tồn tại trong phiên; bỏ chọn applet là mất. Nếu thẻ không hỗ trợ khóa tạm, applet dùng khóa bền và tự `clearKey()` trong `deselect()` |
| Cờ "đã xác thực" của `OwnerPIN` | do JCRE quản lý | Mất khi reset thẻ; applet gọi `pin.reset()` trong `deselect()` |

## 3. Bảng lệnh APDU

CLA = `B0` (giống ví dụ kết nối của cô). Dữ liệu dạng `[L][giá trị]` gọi là LV. PIN/PUK/PIN quản trị là chuỗi ASCII 4–16 ký tự; PUK quản trị 12–16 ký tự.

| INS | Tên | P1 / P2 | Data gửi xuống | Trả về | Điều kiện | Chức năng |
|---|---|---|---|---|---|---|
| `10` | GET_STATUS | – | – | `state, PIN còn, PUK còn, cờ, lenINFO(2), lenCONTACT(2), lenPHOTO(2), Lid, mã SV, Lno, số thẻ, kdfIter(2)`. Cờ: `01` QT đã xác thực · `02` phiên PIN · `04` **chưa đổi PIN lần đầu** · `08` thẻ có escrow | luôn được (kể cả thẻ khóa) | Cắm thẻ |
| `20` | VERIFY_ADMIN | – | PIN quản trị | – | | Đăng nhập QT trên thẻ |
| `21` | VERIFY_PIN | – | PIN | – | ACTIVE | F2 |
| `22` | CHANGE_PIN | – | LV(PIN cũ) LV(PIN mới) | – | ACTIVE; khi đang cờ `04` thì PIN mới **phải khác** PIN cũ (`6A80`) | F3; bỏ cờ "chưa đổi PIN" |
| `23` | UNBLOCK_PIN | – | LV(PUK) LV(PIN mới) | – | ACTIVE | F4; bỏ cờ "chưa đổi PIN" |
| `24` | UNBLOCK_ADMIN | – | LV(PUK quản trị) LV(PIN quản trị mới) | – | mọi trạng thái (kể cả LOCKED); cần thẻ đã cài kèm PUK quản trị, không thì `6985` | Khôi phục PIN quản trị bị khóa, không mất dữ liệu (F-02). PUK sai: `6300`, không đếm lần |
| `25` | RESET_PIN_ESCROW | – | LV(RK 16 byte) LV(PIN tạm) | – | ACTIVE + QT đã xác thực + thẻ có escrow (không có → `6985`; chưa QT → `6982`); RK sai → `6984` (kiểm **trước** khi mở DEK) | Admin cấp lại PIN khi sinh viên quên cả PIN lẫn PUK; DEK giữ nguyên, PIN đếm về 3, đặt cờ `04` |
| `30` | INIT_CARD | P1 `01` PIN ban đầu **bắt đổi** · `00` sinh viên tự đặt tại quầy | LV(mã SV) LV(PIN) LV(PUK) [LV(số thẻ 4–24)] [LV(RK 16)] | – | BLANK + QT | F1 |
| `31` | GET_PUBKEY | – | – | `Lmod(2) modulus Lexp(2) exponent` | ACTIVE | F1 |
| `32` | AUTH_CARD | – | challenge 8–64 byte | chữ ký RSA của `'A' Lid mãSV challenge` | ACTIVE | F7 |
| `33` | SET_LOCK | P1 `01` khóa / `00` mở | – | – | QT, đã phát hành | F10 |
| `40` | WRITE_OBJ | P1 đối tượng `01` INFO `02` CONTACT `03` PHOTO; P2 số khối | bản rõ **đã đệm**, bội 16, ≤ 240 | – | PIN; INFO/PHOTO thêm QT | F1, F6 |
| `41` | READ_OBJ | P1 đối tượng; P2 số khối | – | bản rõ (còn đệm) ≤ 240 | PIN | F5 |
| `50` | GET_BALANCE | – | – | `số dư(2) bộ đếm(2) số bản ghi(1)` | PIN | F8 |
| `51` | TOPUP | – | LV(PIN) `số tiền(2) thời gian(4) nonce(8)` | `số dư(2) bộ đếm(2) chữ ký(128)` | ACTIVE | F8 |
| `52` | PAY | – | như `51` | như `51` | ACTIVE | F8 |
| `53` | GET_LOG | – | – | n × 12 byte, mới nhất trước | PIN | F8, F9 |
| `60` | CHECK_IN | – | `mã phòng(2) thời gian(4) nonce(8)` | `số dư(2) bộ đếm(2) chữ ký(128)` | ACTIVE, **không cần PIN** | F9 |

Bản ghi nhật ký 12 byte: `[loại 01 nạp / 02 trả / 03 điểm danh][00][giá trị(2)][số dư sau(2)][bộ đếm(2)][thời gian(4)]`.

Thông điệp thẻ ký cho `51/52/60`: `[loại][Lid][mã SV][giá trị(2)][số dư(2)][bộ đếm(2)][thời gian(4)][nonce(8)]`.

### 3.1 Status word

| SW | Hằng trong applet | Nghĩa | Thông báo trên giao diện (`CardClient.describe`) |
|---|---|---|---|
| `90 00` | – | Thành công | – |
| `63 Cx` | `SW_WRONG_SECRET_BASE` | Sai PIN/PUK/PIN QT, còn x lần | "Sai mã, còn x lần thử" |
| `69 83` | `SW_SECRET_BLOCKED` | Đã khóa do sai quá số lần | "Mã đã bị khóa…" |
| `69 82` | `ISO7816.SW_SECURITY_STATUS_NOT_SATISFIED` | Chưa nhập PIN / chưa đăng nhập QT | "Chưa xác thực…" |
| `69 85` | `ISO7816.SW_CONDITIONS_NOT_SATISFIED` | Sai trạng thái (vd khởi tạo thẻ đã phát hành) | |
| `69 86` | `ISO7816.SW_COMMAND_NOT_ALLOWED` | **Chưa đổi PIN lần đầu**: chặn `requireSession` (đọc/ghi dữ liệu, số dư, nhật ký), TOPUP/PAY, CHECK_IN. Admin đã xác thực vẫn ghi được lúc phát hành | "Phải đổi PIN lần đầu trước khi dùng thẻ" |
| `69 84` | `SW_ESCROW_WRONG` | Khóa khôi phục gửi cho `RESET_PIN_ESCROW` sai (không làm hỏng dữ liệu vì kiểm trước khi giải mã) | "Khóa khôi phục không đúng" |
| `64 00` | `SW_CARD_LOCKED` | Thẻ bị khóa – trả ngay lúc SELECT, đúng như `connectCard()` trong tài liệu kết nối | "Thẻ đã bị khóa" |
| `6A 83` / `6A 84` / `6A 85` | lấy theo applet mẫu *Wallet* của Java Card Kit | Số tiền sai / vượt trần / không đủ số dư | |
| `6A 80`, `67 00`, `6B 00`, `6A 86` | ISO7816 | Sai dữ liệu / độ dài / P1P2 | |
| `6D 00`, `6E 00` | ISO7816 | Sai INS / CLA | |

## 4. Máy trạng thái

```text
            cài applet (JCIDE)                 SET_LOCK 01 (QT)
 (không có) ───────────────▶ BLANK ──INIT_CARD──▶ ACTIVE ◀────────────▶ LOCKED
                               (cần QT)                SET_LOCK 00 (QT)     ▲
                                                                            │ sai PUK đủ 5 lần
 Trong ACTIVE, PIN có trạng thái riêng:                                     │
   Chưa xác thực ──VERIFY_PIN đúng──▶ Đã xác thực (mở DEK) ──deselect/reset──▶ Chưa xác thực
   Sai 3 lần ──▶ PIN bị khóa ──UNBLOCK_PIN (PUK đúng)──▶ PIN mới, bộ đếm = 3 ─┘

 Cờ pinMustChange (độc lập với trạng thái trên):
   INIT_CARD P1=01 / RESET_PIN_ESCROW ──▶ pinMustChange = true ──CHANGE_PIN / UNBLOCK_PIN──▶ false
   Khi true: mọi chức năng thường trả 6986 (xem mục 5.1)
```

`state = ACTIVE` được ghi **sau cùng** trong `INIT_CARD`: rút thẻ giữa chừng thì thẻ vẫn BLANK, phát hành lại được.

> Lưu ý (phân tích mã, **chưa test** vì jCardSim không giả lập được rút thẻ): `cardIdLen` được ghi *trước* `state`, nên thẻ `INIT` dở vẫn qua được kiểm tra `cardIdLen != 0` của `SET_LOCK`; admin gọi `SET_LOCK 00` sẽ đưa thẻ dở sang ACTIVE. Cách xử lý khi gặp: `GET_STATUS` thấy `state = BLANK` mà mã SV không rỗng thì **phát hành lại bằng `INIT_CARD`** (vẫn được vì còn BLANK), không dùng `SET_LOCK`.

## 5. Thiết kế bảo mật

### 5.1 PIN được "mã hóa" thế nào (PBKDF2, cập nhật 18/12/2026)

Trước 18/12 thẻ chỉ băm SHA-256 một lần (dò PIN 6 số mất ~0,2 giây, F-11). Nay dùng **PBKDF2-HMAC-SHA256** tự cài trên thẻ (Java Card 2.2.2 không có HMAC/PBKDF2 sẵn; chỉ có `MessageDigest`):

```text
DK       = PBKDF2-HMAC-SHA256( mật khẩu = PIN|PUK|PIN QT|PUK QT,
                               salt = salt_thẻ(16) ‖ byte vai trò, số vòng = kdfIter )
             vai trò: PIN='N' (4E) · PUK='U' (55) · PIN QT='A' (41) · PUK QT='B' (42)
             U1 = HMAC(P, salt‖role‖00 00 00 01) ; Ui = HMAC(P, U(i-1)) ; DK = U1 ⊕ U2 ⊕ … ⊕ U(kdfIter)
giá trị lưu trong OwnerPIN = SHA-256( 'P' ‖ DK )            ← chỉ để đối chiếu PIN
KEK                         = SHA-256( 'K' ‖ DK )[0..16]    ← khóa bọc DEK
```

- Thẻ **không lưu PIN** và không lưu DK: đọc trộm EEPROM chỉ thấy giá trị đối chiếu; muốn dò phải chạy lại PBKDF2 cho từng ứng viên (đo: ~0,27 ms/lần trên PC → 10⁶ PIN ≈ 271 giây một luồng; chậm hơn bản cũ ~1000 lần).
- `salt` riêng từng thẻ + byte vai trò → cùng PIN `123456` ở hai thẻ, hoặc PIN trùng PUK, cho DK khác nhau.
- Tiền tố miền băm `'P'` ≠ `'K'` ≠ `'E'`: giá trị đối chiếu, khóa bọc và giá trị kiểm khóa khôi phục **không bao giờ trùng nhau**.
- Số vòng `kdfIter` là tham số cài đặt thứ 3 (xem [04-moi-truong-cau-hinh.md](04-moi-truong-cau-hinh.md)); thẻ thật cần chọn số vòng sao cho một lệnh APDU không quá vài giây (chưa đo trên thẻ thật).
- Dùng `OwnerPIN` để có sẵn bộ đếm sai được JCRE bảo vệ (không tham gia giao dịch), `getTriesRemaining()`, `isValidated()`.
- **PIN mặc định + đổi lần đầu:** `INIT_CARD P1=01` hoặc `RESET_PIN_ESCROW` đặt `pinMustChange`. Khi cờ bật, `requireSession()`, `TOPUP/PAY`, `CHECK_IN` trả **`6986`**; `CHANGE_PIN` (PIN mới phải khác PIN cũ) hoặc `UNBLOCK_PIN` tắt cờ. Phát hành không cần sinh viên có mặt (mục 6).
- **Chính sách PIN** (đủ độ dài, khác PIN cũ và PIN mặc định, không lặp một chữ số, không là dãy liên tiếp, không nằm trong danh sách PIN phổ biến, không trùng ngày/năm sinh) kiểm ở phần mềm (`PinPolicy.problem`); thẻ chỉ kiểm độ dài 4–16 (F-12).

### 5.2 Khóa dữ liệu AES: DEK, KEK và khóa khôi phục (escrow)

```text
Lúc phát hành:  DEK = 16 byte ngẫu nhiên (RandomData)           ← khóa thật sự mã dữ liệu
                KEK_pin = SHA-256('K'‖PBKDF2(PIN))[0..16]       dekByPin = AES-ECB(KEK_pin, DEK)
                KEK_puk = SHA-256('K'‖PBKDF2(PUK))[0..16]       dekByPuk = AES-ECB(KEK_puk, DEK)
                RK      = khóa khôi phục 16 byte do MÁY TRƯỜNG tính                dekByEsc = AES-ECB(RK, DEK)
                escCheck = SHA-256('E' ‖ RK)    (thẻ giữ để kiểm RK; không giữ RK)

Nhập PIN đúng:  KEK_pin → giải dekByPin → DEK nằm trong khóa tạm (RAM) cho đến khi bỏ chọn
Đổi PIN:        DEK (đang mở) → bọc lại bằng KEK_pin_mới, ghi dekByPin + giá trị PIN + cờ trong 1 giao dịch
Quên PIN:       PUK đúng → KEK_puk → DEK → bọc bằng KEK của PIN mới
Quên cả PUK:    Admin (VERIFY_ADMIN) + RK → kiểm escCheck → dekByEsc → DEK → bọc bằng KEK(PIN tạm), cờ "phải đổi PIN"
```

**RK do máy trường tính, không ai gõ:** `RK = HMAC-SHA256(K_trường, "ESC1|" + số thẻ + "|" + nonce)[0..16]`. `K_trường` nằm trong file `escrow.key` cạnh `app.properties` (dòng `SBC-SCHOOL-KEY-V1 <64 hex>`, tự sinh lần đầu, đã đưa vào `.gitignore`); `nonce` ngẫu nhiên riêng từng thẻ lưu ở cột `the.escrow_nonce`. Mất `escrow.key` = mất khả năng cấp lại PIN bằng escrow → **phải sao lưu**.

Vì sao không dùng thẳng KEK_pin để mã dữ liệu?

| | Mã thẳng bằng khóa từ PIN | DEK bọc bằng KEK (nhóm mình) |
|---|---|---|
| Đổi PIN | Phải giải mã + mã lại toàn bộ ~8 KB; rút thẻ giữa chừng là hỏng dữ liệu | Chỉ ghi lại 16 byte + giá trị PIN trong 1 giao dịch |
| Quên PIN | Mất hết dữ liệu | Mở bằng PUK (hoặc escrow), dữ liệu còn nguyên |
| Vẫn đúng yêu cầu "khóa tạo từ PIN"? | Có | Có: không có PIN (hoặc PUK/RK) thì không có DEK |

Escrow là **cửa hậu có kiểm soát**: ai có `escrow.key` + PIN quản trị + thẻ + nonce trong DB thì mở được DEK. Đánh đổi này nằm trong yêu cầu của cô ("cấp lại PIN vẫn giải mã được"); giảm nhẹ bằng việc tách `escrow.key` khỏi DB, RK riêng từng thẻ (lộ thẻ này không lộ thẻ khác) và buộc sinh viên đổi PIN ngay sau khi được cấp lại.

### 5.3 Mã hóa dữ liệu

- Java Card 2.2.2 chỉ có `Cipher.ALG_AES_BLOCK_128_CBC_NOPAD` và `ALG_AES_BLOCK_128_ECB_NOPAD` (không có chế độ tự đệm PKCS5) → **máy tính đệm** theo ISO/IEC 9797-1 phương pháp 2 (`80 00 … 00`) trước khi gửi, thẻ chỉ nhận dữ liệu bội 16.
- Dữ liệu chia khối 240 byte (15 khối AES, vừa 1 APDU). Mỗi khối mã CBC riêng với IV = IV gốc của đối tượng (ngẫu nhiên mỗi lần ghi lại) với **byte cuối (byte 15)** XOR số thứ tự khối (`makeIv`).
- **Ảnh trong CSDL** (cột `sinh_vien.anh`) cũng mã hóa: `"SBC1" ‖ IV(12) ‖ AES-GCM(ảnh)`, AAD = mã SV (chép sang bản ghi khác thì giải mã hỏng), khóa = `HMAC-SHA256(K_trường, "PHOTO1")[0..16]`. Ảnh cũ chưa mã hóa vẫn đọc được (không có tiền tố `SBC1`).
- Thẻ tự mã/giải mã; khóa không bao giờ ra khỏi thẻ. Máy tính chỉ thấy bản rõ **sau khi** chủ thẻ nhập PIN.

### 5.4 RSA

- `KeyPair(ALG_RSA_CRT, LENGTH_RSA_1024).genKeyPair()` ngay trên thẻ lúc phát hành. Khóa bí mật không có lệnh nào đọc ra.
- Khóa công khai (`GET_PUBKEY`) lưu vào bảng `the` của CSDL **lúc phát hành, khi thẻ đang ở tay phòng Đào tạo**. Về sau phần mềm luôn lấy khóa từ CSDL, không lấy từ thẻ đang cắm (thẻ giả cũng tự đưa được khóa của nó).
- Ký bằng `Signature.ALG_RSA_SHA_PKCS1` = SHA-1 + PKCS#1 v1.5 → phía Java kiểm bằng `Signature.getInstance("SHA1withRSA")`. Java Card 2.2.2 không có `ALG_RSA_SHA_256_PKCS1`; nêu là hạn chế của nền tảng. Đã đối chiếu [tài liệu API 2.2.2 của lớp `Signature`](https://www.win.tue.nl/pinpasjc/docs/apis/jc222/javacard/security/Signature.html) (24/11/2026): các hằng RSA chỉ có SHA-1 / MD5.
- **Xác thực thẻ** (F7): máy tính sinh challenge 16 byte ngẫu nhiên → thẻ ký `'A' ‖ mã SV ‖ challenge` → máy tính kiểm. Challenge mới mỗi lần nên chép lại chữ ký cũ vô dụng.
- **Biên nhận** (F8, F9): thẻ ký sau khi đã cập nhật số dư. Tiền tố loại (`01/02/03`) khác `'A'` nên chữ ký xác thực không dùng giả làm biên nhận **loại 01/02/03** được. Riêng chữ ký xác thực mang tiền tố `41` và thẻ ký cho challenge tùy ý (không cần PIN), nên trước đây một biên nhận giả loại `41` ghép từ chữ ký `AUTH_CARD` lọt được vào CSDL (F-10). **Đã sửa 24/11/2026:** `CardRepository.recordReceipt` từ chối `type` ngoài {1, 2, 3} bằng kết quả `BAD_TYPE` (kiểm trước khi kiểm chữ ký, không ghi sổ, không đổi `bo_dem_cuoi`).

### 5.5 Toàn vẹn khi rút thẻ, chống lặp

| Tình huống | Xử lý |
|---|---|
| Rút thẻ giữa lúc cập nhật số dư | `beginTransaction` → số dư, bộ đếm, nhật ký → `commitTransaction`: cả ba cùng còn hoặc cùng mất (TH3) |
| Rút thẻ giữa lúc đổi PIN | `dekByPin` + `pin.update` trong một giao dịch |
| Rút thẻ giữa lúc ghi một khối dữ liệu | `Util.arrayCopy` vào mảng bền là nguyên tử; độ dài `objLen` chỉ cập nhật **sau** khi dữ liệu đã ghi |
| Thẻ trừ tiền xong nhưng máy tính chưa nhận được biên nhận | Lần sau cắm thẻ: đọc `GET_LOG`, so bộ đếm với `bo_dem_cuoi` trong CSDL; trang Ví hiện chip "Thẻ có N giao dịch chưa ghi sổ". Chỉ **phát hiện**, không tự khôi phục: nhật ký thẻ không có chữ ký nên không đưa vào CSDL được (F-08) |
| Gửi lại biên nhận cũ vào CSDL | `bo_dem` phải > `bo_dem_cuoi`, thêm `UNIQUE(the_id, bo_dem)` → REPLAY |
| Sửa số tiền trên biên nhận | Chữ ký sai → BAD_SIGNATURE |
| Dò PIN | 3 lần sai khóa PIN (bộ đếm nằm ở EEPROM nên rút thẻ không reset được); PUK 5 lần sai chuyển thẻ sang LOCKED. Admin mở khóa bằng `SET_LOCK 00` (PUK về 5 lần), **dữ liệu, số dư, khóa RSA còn nguyên** – đúng yêu cầu của cô: mở khóa không được làm mất dữ liệu |

### 5.6 Giới hạn (nói thẳng khi bị hỏi)

- PIN 6 số chỉ có 10⁶ khả năng: nếu kẻ tấn công **đọc được toàn bộ EEPROM** thì vẫn dò offline được, nhưng **đã làm chậm ~1000 lần (18/12)**: trước đây SHA-256 một lần (F-11: ~0,2 giây cho PIN 6 số, ~1,5 phút cho PUK 8 số); nay PBKDF2 1000 vòng đo được ~0,27 ms/lần → 10⁶ PIN ≈ 271 giây, PUK 8 số ≈ 4,8 giờ trên một luồng PC. Vẫn chưa an toàn tuyệt đối (GPU/nhiều luồng nhanh hơn; tăng `kdfIter` được nhưng thẻ thật chậm theo). Thẻ thật dựa thêm vào phần cứng chống đọc trộm; giả lập thì không.
- Thời gian do máy tính gửi, thẻ không có đồng hồ → chỉ dùng để ghi sổ, không dùng làm điều kiện bảo mật.
- SHA-1 trong chữ ký là do giới hạn của Java Card 2.2.2.
- Mã SV lưu rõ (có chủ đích, mục 2.1).
- Dữ liệu AES-CBC **không có MAC** (F-13): ai ghi được EEPROM lật 1 bit bản mã thì khối kế tiếp bị lật đúng bit đó mà thẻ không báo lỗi.
- Phần mềm kết nối SQL Server bằng tài khoản `sa` (`app.properties`): chưa tách quyền ở CSDL. Hướng sửa: tạo tài khoản riêng chỉ có quyền trên database `the_sinh_vien`.

**Kết quả kiểm thử chuyên sâu** (24/11/2026): [code/run-deep-test.cmd](code/run-deep-test.cmd) (167 kiểm tra, fuzz 4400 APDU, đối chiếu AES/SHA-256 độc lập bằng JDK) và [code/run-deep-test2.cmd](code/run-deep-test2.cmd) (31 kiểm tra, dò PIN offline, phản hồi cụt từ thẻ, **4200 thao tác ngẫu nhiên đối chiếu với mô hình Java viết riêng, 0 lệch**). Cả hai: 0 kiểm tra sai. Test tìm ra 19 điểm yếu; **F-01, F-02, F-10 đã sửa trong mã (cùng ngày, xem dưới bảng), còn lại chưa sửa** (mã F-xx trùng với đầu ra của test):

| Mã | Mức | Điểm yếu | Khi bị hỏi / hướng sửa |
|---|---|---|---|
| F-01 | Trung bình · **đã sửa** | Trước: cài applet **không có tham số** thì PIN quản trị mặc định là công khai `12345678`. Nay: thiếu/sai tham số thì applet **từ chối cài** (`6A80`), không còn PIN mặc định | Phải điền "Application Specific Parameters" trong JCIDE, quên thì báo lỗi cài đặt chứ không cài ra thẻ có PIN công khai |
| F-02 | **Cao** · **đã sửa (có điều kiện)** | Trước: 5 lệnh `VERIFY_ADMIN` sai (không cần biết bí mật nào) khóa **vĩnh viễn** PIN quản trị, chỉ còn cài lại applet = mất dữ liệu (đúng loại lỗi cô trừ điểm). Nay: lệnh `UNBLOCK_ADMIN 24` dùng **PUK quản trị** (nạp lúc cài) đặt lại PIN quản trị, dữ liệu thẻ còn nguyên, dùng được cả khi thẻ đang LOCKED | Điều kiện: thẻ phải cài kèm PUK quản trị; thẻ chỉ cài PIN quản trị vẫn khóa vĩnh viễn như cũ. Chi tiết dưới bảng |
| F-03 | Thấp so với đề bài (test in "CAO về nghiệp vụ" vì xét ngoài đề bài) | Nạp tiền chỉ cần PIN chủ thẻ; thẻ không phân biệt thu ngân. Theo cô, nạp tiền thuộc Admin/thu ngân **qua phần mềm**, nên đạt yêu cầu | Trả lời đúng như vậy; hướng mở rộng: PIN thu ngân trên thẻ |
| F-04 | Trung bình | `CHECK_IN` không cần PIN: ai quẹt cũng ghi được; 10 lần liên tiếp đẩy hết lịch sử nạp/trả khỏi nhật ký 10 ô, bộ đếm tăng nên chip "chưa ghi sổ" báo động giả | Mục đích điểm danh là chứng minh có thẻ thật; muốn chặt thì bật PIN |
| F-06 | Thấp | Ghi đối tượng vượt dung lượng bị từ chối nhưng dữ liệu cũ của đối tượng đó đã mất (khối 0 đã ghi đè) | Kiểm tổng dung lượng trước khi ghi khối 0 |
| F-07 | Thấp | `READ_OBJ` khối P2 ≥ 137 trả `6F00` thay vì `6B00` (`chunk*240` tràn `short`) | Kiểm `chunk` trước khi nhân |
| F-08 / F-09 | Thấp | Biên nhận thật đến muộn (bộ đếm nhỏ hơn) bị coi là REPLAY; bộ đếm 16 bit quay vòng 65535 → 0 | Dùng bộ đếm 32 bit hoặc so sánh có tràn |
| F-10 | Trung bình · **đã sửa** | Trước: `recordReceipt` không kiểm loại, biên nhận giả loại `41` ghép từ chữ ký `AUTH_CARD` vào được CSDL, đẩy `bo_dem_cuoi` lên cao nên biên nhận thật sau đó bị REPLAY và chip "Khớp CSDL" bị đánh lừa. Nay: `type` ngoài {1, 2, 3} → `BAD_TYPE`, không ghi sổ | Phần mềm hiện "Loại biên nhận không hợp lệ – không ghi sổ" (màn Thu ngân) |
| F-11 | Trung bình · **giảm nhẹ 18/12** | Dò PIN/PUK offline khi đọc được EEPROM | PBKDF2 1000 vòng + salt theo vai trò (xem trên); chưa loại bỏ hẳn |
| F-12 | Thấp · **giảm nhẹ 18/12** | Thẻ chấp nhận PIN trùng PUK và PIN yếu (`0000`, `1234`) | `PinPolicy.problem` chặn ở phần mềm (độ dài, khác PIN cũ/PIN mặc định, không lặp một chữ số, không dãy liên tiếp, không PIN phổ biến, không trùng ngày/năm sinh); thẻ vẫn chỉ kiểm độ dài 4–16 và **chưa** chặn PIN trùng PUK |
| F-14 | Thấp | `CardClient` không kiểm độ dài phản hồi; khi thẻ/đầu đọc trả dữ liệu ngắn sẽ ném `ArrayIndexOutOfBounds`. Giao diện không sập (mọi lệnh đi qua `Task.run`) nhưng hiện thông báo kỹ thuật | Kiểm `r.length` trước khi đọc |

**Cách sửa F-01 / F-02 / F-10 và giới hạn còn lại** (đều đã kiểm bằng `run-deep-test.cmd`, 167/167):

- **Tham số cài đặt** (F-01, F-02): `La data` = `PIN quản trị` hoặc `PIN quản trị | 00 | PUK quản trị`, byte `00` ngăn cách. PIN 4–16 ký tự, PUK quản trị 12–16 ký tự. Applet kiểm **trước khi cấp phát bộ nhớ**; thiếu tham số, PIN/PUK sai độ dài, hoặc `La` lớn hơn dữ liệu thật đều bị từ chối bằng `6A80` (jCardSim bọc thành `SystemException`). Cài chỉ PIN (như `87654321` cũ) vẫn được.
- **Vì sao PUK quản trị không đếm lần sai:** đếm lần sai chính là cách kẻ cầm thẻ khóa được admin (F-02). Bỏ bộ đếm thì kẻ cầm thẻ không khóa được đường khôi phục; thay vào đó **độ dài ≥ 12 ký tự** làm nhiệm vụ chống dò (10¹² khả năng, mỗi lần thử một APDU).
- **Sau khi mở khóa:** PIN quản trị mới đặt qua `OwnerPIN.update` (bộ đếm về 5, bỏ cờ đã xác thực), phải `VERIFY_ADMIN` lại; PIN/PUK sinh viên, DEK, số dư, nhật ký, khóa RSA không bị chạm.
- **Còn hạn chế:** (1) thẻ cài không kèm PUK quản trị thì `UNBLOCK_ADMIN` trả `6985`, vẫn khóa vĩnh viễn; (2) PUK quản trị là bí mật của trường, phải giữ ngoài CSDL và ngoài thẻ; (3) phần mềm đã có `CardClient.unblockAdmin` và cấu hình `card.sim.adminPuk` cho thẻ giả lập nhưng **chưa có màn hình** để nhập PUK quản trị; (4) chưa thử trên JCIDE/thẻ thật: cần kiểm JCIDE báo lỗi cài đặt thế nào khi thiếu tham số, và chuỗi `PIN 00 PUK` gõ ở ô Application Specific Parameters có tới applet đúng như jCardSim không.

Hai giới hạn của **trình giả lập** (không phải lỗi applet): jCardSim trả cùng một dãy ngẫu nhiên cho mọi thẻ mới nên hai thẻ có salt/DEK trùng (SIM-01); `reset()` của jCardSim không xóa phiên PIN/admin nên **không chứng minh được** "rút nguồn thì mất phiên" (SIM-02) – phải thử trên JCIDE/thẻ thật (đường `deselect()` đã kiểm đạt).

## 6. Các luồng chính

**Cắm thẻ (mọi màn hình):** `SELECT` (→ `64 00` thì báo thẻ khóa) → `GET_STATUS` (lấy mã SV, số lần PIN còn) → tra CSDL lấy khóa công khai → `AUTH_CARD` → sai chữ ký thì báo **thẻ giả**, dừng.

**Phát hành thẻ (QT)** — cập nhật 18/12: (1) `ProfileValidator` + `PhotoCheck` kiểm toàn bộ dữ liệu, báo mọi lỗi một lượt; (2) lưu `sinh_vien` (CCCD, thường trú, ảnh mã hóa chỉ ở DB); (3) `VERIFY_ADMIN`; (4) `CardRepository.nextCardNo` cấp số thẻ `KMA-yyyyMMdd-NNNNNN`, `SchoolKey` tính RK; (5) `INIT_CARD(P1, mã SV, PIN ban đầu, PUK, số thẻ, RK)` — PIN ban đầu là PIN mặc định (`app.pin.default`), PIN ngẫu nhiên hoặc PIN sinh viên tự chọn (`PinPolicy.Mode`); (6) `GET_STATUS` đọc `kdfIter`; (7) `GET_PUBKEY`; (8) `VERIFY_PIN` bằng PIN ban đầu rồi `WRITE_OBJ` INFO, CONTACT, PHOTO (admin được ghi dù thẻ còn cờ `6986`); (9) `saveIssuedCard` ghi bảng `the` **sau cùng** (số thẻ, nonce, `kdf_iter`, chế độ PIN, người phát hành, vân tay khóa công khai); (10) in phiếu bàn giao (PIN, PUK). Sinh viên **không cần có mặt** để đặt PIN.

**Dùng thẻ lần đầu:** cắm thẻ → `GET_STATUS` thấy cờ `04` → nhập PIN mặc định → mọi chức năng báo `6986` → `FirstPinDialog` bắt đặt PIN mới (≠ PIN cũ, qua `PinPolicy`) → `CHANGE_PIN` → `markActivated` ghi `ngay_kich_hoat`.

**Sinh viên xem / sửa thông tin:** cắm thẻ → nhập PIN (`VERIFY_PIN`, sai thì hiện "còn x lần") → `READ_OBJ` từng đối tượng → sửa CONTACT → `WRITE_OBJ 02`.

**Thanh toán:** thu ngân nhập số tiền + dịch vụ → sinh viên nhập PIN → `PAY` → nhận biên nhận → `CardRepository.recordReceipt` (kiểm chữ ký, bộ đếm) → in hóa đơn.

**Điểm danh:** chọn phòng/môn → quẹt thẻ → `CHECK_IN` → kiểm chữ ký → ghi `giao_dich` loại CHECKIN.

**Quên PIN:** nhập PUK + PIN mới → `UNBLOCK_PIN` → `VERIFY_PIN(PIN mới)`.

**Quên cả PIN lẫn PUK (admin):** thẻ LOCKED thì `SET_LOCK 00` trước → `VERIFY_ADMIN` → phần mềm lấy `so_the` + `escrow_nonce` từ DB, tính RK bằng `SchoolKey` → `RESET_PIN_ESCROW(RK, PIN tạm)` → thẻ kiểm `escCheck` (sai → `6984`) → bọc lại DEK → PIN tạm hiện cho admin, sinh viên phải đổi ngay; ảnh/thông tin cũ vẫn đọc được.

## 7. CSDL

**SQL Server** (đã chốt). Schema: [schema-sqlserver.sql](code/host/src/sinhvien/host/db/schema-sqlserver.sql) – phần mềm tự chạy khi khởi động, tự `CREATE DATABASE` nếu chưa có. Bản SQLite cùng cấu trúc cho bộ test: [schema-sqlite.sql](code/host/src/sinhvien/host/db/schema-sqlite.sql). Mọi câu SQL trong `CardRepository` viết theo cú pháp chung (không `TOP`/`LIMIT` – giới hạn số dòng bằng `setMaxRows`; gộp theo ngày trong Java) nên chạy được cả hai.

| Bảng | Vai trò | Ghi chú |
|---|---|---|
| `sinh_vien` | Hồ sơ gốc của trường (để phát hành lại thẻ), kèm ảnh `VARBINARY(MAX)` **đã mã hóa AES-GCM** | Cột chữ `NVARCHAR` cho tiếng Việt. Thêm **`so_cccd`, `dia_chi_thuong_tru` chỉ nằm ở DB** (không bao giờ xuống thẻ; `COALESCE` giữ nguyên khi sửa thẻ). Mã hóa trên thẻ là để bảo vệ khi **mất thẻ** |
| `the` | Mỗi lần phát hành 1 dòng: khóa công khai (hex), trạng thái, lý do khóa, `bo_dem_cuoi` | Phát hành lại → dòng cũ `REVOKED`; báo mất → `LOCKED`. **Cột mới 18/12:** `so_the` (UNIQUE `uq_the_so_the`), `escrow_nonce`, `kdf_iter`, `che_do_pin` (DEFAULT/RANDOM/OWN), `nguoi_phat_hanh`, `ngay_kich_hoat`, `van_tay_khoa`. CSDL cũ tự nâng cấp khi khởi động (SQL Server: `COL_LENGTH` + `ALTER`; SQLite: `upgradeSqlite`) |
| `giao_dich` | Biên nhận nạp / trả / điểm danh đã kiểm chữ ký, gắn với dòng `the` đã ký (`the_id`) | `UNIQUE(the_id, bo_dem)`: bộ đếm là của **từng thẻ**, thẻ phát hành lại cho cùng mã SV chạy lại từ 0 (R-06, sửa 02/12) |
| `nguoi_dung` | Tài khoản đăng nhập phần mềm theo vai trò | Mật khẩu băm + salt |
| `phong` | Mã phòng điểm danh | |

## 8. Kiến trúc phần mềm máy tính

Đã viết xong ([code/host/src/](code/host/src/)), ảnh từng màn ở [images/giao-dien/](images/giao-dien/).

```text
sinhvien.host  ← lõi, không biết gì về giao diện (có bộ test 49 kịch bản)
  AppConfig ← app.properties
  ApduChannel ─┬─ PcscChannel    (JCIDE / đầu đọc thật, card.mode=pcsc)
               └─ SimCardChannel (jCardSim chạy StudentCard trong phần mềm, card.mode=jcardsim)
  LoggingChannel (nhật ký APDU, che PIN) → CardClient (mỗi lệnh APDU = 1 hàm)
  CardCrypto, ProfileTlv
  ProfileValidator, PhotoCheck   (kiểm dữ liệu + ảnh, báo mọi lỗi một lượt)
  PinPolicy (chế độ PIN, chính sách PIN mới), CardNumber (KMA-yyyyMMdd-NNNNNN)
  SchoolKey (escrow.key → RK từng thẻ, khóa mã ảnh DB), Permissions (ma trận vai trò × chức năng)
  DatabaseBootstrap → CardRepository (JDBC: SQL Server / SQLite)
sinhvien.ui    ← Swing + FlatLaf
  App → LoginDialog → MainView (thanh bên theo vai trò + header chip thẻ + Nhật ký APDU)
  CardSession: trạng thái thẻ dùng chung, chuỗi chặn SELECT → GET_STATUS → khóa công khai CSDL → AUTH_CARD
  Task: chạy APDU/CSDL ngoài luồng giao diện, hiện lỗi tiếng Việt
  11 màn: Dashboard, IssueCard, BatchIssue (cấp hàng loạt), Students, MyInfo, Pin, Wallet, Cashier, Attendance, Security, Stats
  FirstPinDialog: bắt đổi PIN lần đầu (Page.withPin gọi khi thẻ còn cờ chưa đổi PIN)
```

| Vai trò (bảng `nguoi_dung`) | Màn hình |
|---|---|
| ADMIN | cả 11 (**chỉ ở máy tính**: phần mềm là ứng dụng Swing, không có bản điện thoại; quy tắc `Permissions.allowed(ADMIN, …, Platform.MOBILE) = false` có sẵn để dự phòng và được `FeatureTest` kiểm, **chưa nối vào giao diện** vì không có app điện thoại) |
| THU_NGAN | Thu ngân, Ví & lịch sử, Bảo mật thẻ |
| GIANG_VIEN | Điểm danh, Bảo mật thẻ |
| Sinh viên (không đăng nhập, dùng thẻ + PIN) | Thông tin thẻ, Mã PIN, Ví & lịch sử, Bảo mật thẻ |

Quy tắc: màn hình **không** tạo `CommandAPDU`, không viết SQL – chỉ gọi `CardClient` / `CardRepository`. Việc chậm (sinh khóa RSA, ghi ảnh, CSDL) chạy qua `Task` (SwingWorker). Phân quyền chia hai tầng: **thẻ** tự kiểm *PIN quản trị* (ghi INFO/ảnh, khởi tạo, khóa/mở khóa) và *PIN chủ thẻ* (nạp, trả, đọc/sửa CONTACT); `CHECK_IN` không cần PIN. **Vai trò** Admin/Thu ngân/Giảng viên là của phần mềm (`Permissions.screens(role)` quyết định, `MainView.pagesFor` chỉ hiện màn hình theo đó; ma trận 16 chức năng hiển thị ở màn Bảo mật thẻ), thẻ không biết ai đang cầm đầu đọc – khớp yêu cầu của cô: nạp tiền thuộc Admin/thu ngân qua phần mềm. Xem mục 5.6 (F-03, F-04).

## Nhật ký

| Ngày | Ai | Thay đổi |
|---|---|---|
| 07/11/2026 | Thu | Bản đầu; khớp mã mẫu đã test 49 kịch bản |
| 08/11/2026 | Thu | CSDL chuyển SQL Server; mục 8 cập nhật theo phần mềm đã viết |
| 24/11/2026 | Thu (+ Claude) | Thêm kết quả kiểm thử chuyên sâu vào 5.6 (bảng F-xx, số đo dò PIN); làm rõ mục 4 (INIT dở), 5.4 (biên nhận loại `41`, đã đối chiếu API 2.2.2), 5.5 (đối soát chỉ phát hiện, mở khóa giữ dữ liệu), 8 (phân quyền hai tầng); đối chiếu yêu cầu của cô trong sổ NotebookLM "Smart" |
| 24/11/2026 | Thu (+ Claude) | **Sửa mã F-01, F-02, F-10:** applet từ chối cài khi thiếu tham số; thêm lệnh `24` UNBLOCK_ADMIN + PUK quản trị (tham số cài đặt `PIN 00 PUK`); `recordReceipt` từ chối loại biên nhận ngoài {1, 2, 3}. Cập nhật bảng lệnh, mục 2.1, 5.4, 5.6 |
| 18/12/2026 | Thu (+ Claude) | **Đợt theo yêu cầu buổi học 16/12:** PBKDF2-HMAC-SHA256 thay SHA-256 đơn (mục 5.1); DEK bọc 3 đường PIN/PUK/escrow, lệnh `25` RESET_PIN_ESCROW, `escrow.key` (5.2); cờ `pinMustChange` + SW `6986`/`6984` (bảng lệnh, 3.1, 4); số thẻ `KMA-yyyyMMdd-NNNNNN` lưu trên thẻ; GET_STATUS mở rộng; ảnh DB mã hóa AES-GCM; cột DB mới + tự nâng cấp; `ProfileValidator`/`PhotoCheck`/`PinPolicy`/`Permissions`; F-11/F-12 giảm nhẹ. Kiểm: SimTest 49/49 (52/52 SQL Server thật), DeepTest 170 đúng, DeepTest2 32 đúng, BatchLockTest 97/97, FeatureTest 126/126 (127/127 SQL Server), CAP 0 lỗi 0 cảnh báo. Tài liệu từng tính năng: [cuoi-ky/](cuoi-ky/README.md) |
| | | |
